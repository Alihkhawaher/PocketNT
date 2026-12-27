// pntvk: Android-side Vulkan daemon for Windows Vulkan programs (driver/vulkan).
// Mirrors pntgpu (driver/gpu/server.cpp):
//   descriptor 0: SOCK_SEQPACKET control socket to the kernel (queries + memory FD passing)
//   descriptor 1: shared memfd containing pntvk::Header + pntvk::kRingSize command ring
//
// Supports `pntvk --probe` to check Vulkan availability and print basic device info.
#include <fcntl.h>
#include <linux/futex.h>
#include <linux/memfd.h>
#include <poll.h>
#include <sys/mman.h>
#include <sys/socket.h>
#include <sys/syscall.h>
#include <unistd.h>
#include <vulkan/vulkan.h>

#include <algorithm>
#include <cerrno>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <vector>

#include "../common/vk_protocol.hpp"
#include "daemon_loop.hpp"
#include "handle_table.hpp"
#include "ring.hpp"
#include "server_dispatch.hpp"
#include "triangle.hpp"

using namespace pntvk;

namespace {

void wake_all(volatile u32* word) {
    syscall(SYS_futex, word, FUTEX_WAKE, INT32_MAX, nullptr, nullptr, 0);
}

struct PhysicalDeviceState {
    VkPhysicalDevice device = VK_NULL_HANDLE;
    VkPhysicalDeviceProperties props{};
    VkPhysicalDeviceFeatures features{};
    VkPhysicalDeviceMemoryProperties memory{};
    std::vector<VkQueueFamilyProperties> queues;
};

struct LogicalDeviceState {
    VkDevice device = VK_NULL_HANDLE;
    VkQueue queue = VK_NULL_HANDLE;
    u32 queue_family = 0;
};

struct VulkanDaemon final : ControlHandler, Backend {
    Header* header = nullptr;
    VkInstance instance = VK_NULL_HANDLE;
    u32 api_version = VK_API_VERSION_1_0;
    std::vector<VkExtensionProperties> instance_exts;
    std::vector<u64> physical_handles;
    HandleTable<PhysicalDeviceState> physicals;
    HandleTable<LogicalDeviceState> devices;
    u32 next_mem_id = 1;

    bool init(bool probe) {
        if (vkEnumerateInstanceVersion) {
            if (vkEnumerateInstanceVersion(&api_version) != VK_SUCCESS) api_version = VK_API_VERSION_1_0;
        }
        u32 ext_count = 0;
        if (vkEnumerateInstanceExtensionProperties(nullptr, &ext_count, nullptr) == VK_SUCCESS && ext_count) {
            instance_exts.resize(ext_count);
            if (vkEnumerateInstanceExtensionProperties(nullptr, &ext_count, instance_exts.data()) != VK_SUCCESS) {
                instance_exts.clear();
            } else {
                instance_exts.resize(ext_count);
            }
        }

        VkApplicationInfo app{};
        app.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
        app.pApplicationName = "PocketNT pntvk";
        app.apiVersion = api_version;

        VkInstanceCreateInfo ci{};
        ci.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
        ci.pApplicationInfo = &app;
        if (vkCreateInstance(&ci, nullptr, &instance) != VK_SUCCESS) {
            if (probe) std::puts("no: vkCreateInstance failed");
            return false;
        }

        u32 dev_count = 0;
        if (vkEnumeratePhysicalDevices(instance, &dev_count, nullptr) != VK_SUCCESS || dev_count == 0) {
            if (probe) std::puts("no: no Vulkan physical device");
            return false;
        }
        std::vector<VkPhysicalDevice> devs(dev_count);
        if (vkEnumeratePhysicalDevices(instance, &dev_count, devs.data()) != VK_SUCCESS || dev_count == 0) {
            if (probe) std::puts("no: vkEnumeratePhysicalDevices failed");
            return false;
        }
        devs.resize(dev_count);

        for (VkPhysicalDevice pd : devs) {
            auto st = std::make_shared<PhysicalDeviceState>();
            st->device = pd;
            vkGetPhysicalDeviceProperties(pd, &st->props);
            vkGetPhysicalDeviceFeatures(pd, &st->features);
            vkGetPhysicalDeviceMemoryProperties(pd, &st->memory);
            u32 qn = 0;
            vkGetPhysicalDeviceQueueFamilyProperties(pd, &qn, nullptr);
            if (qn) {
                st->queues.resize(qn);
                vkGetPhysicalDeviceQueueFamilyProperties(pd, &qn, st->queues.data());
                st->queues.resize(qn);
            }
            const u64 h = physicals.insert(std::move(st));
            if (h) physical_handles.push_back(h);
        }

        if (probe) {
            auto first = physicals.get(physical_handles[0]);
            const u32 v = first ? first->props.apiVersion : api_version;
            std::printf("gpu %s\nvulkan %u.%u.%u\ndevices %zu\nok\n",
                        first ? first->props.deviceName : "unknown",
                        VK_API_VERSION_MAJOR(v), VK_API_VERSION_MINOR(v), VK_API_VERSION_PATCH(v),
                        physical_handles.size());
        }
        return !physical_handles.empty();
    }

    ~VulkanDaemon() override {
        // The process ends with it, and the driver frees what programs left behind, devices too.
        instance = VK_NULL_HANDLE;
    }

    static u64 read_handle(const u8* in, u32 in_size) {
        if (in_size < sizeof(u64)) return 0;
        u64 h = 0;
        std::memcpy(&h, in, sizeof(h));
        return h;
    }

    i32 on_query(Op op, const u8* in, u32 in_size, std::vector<u8>& out) override {
        out.clear();
        switch (op) {
        case Op::Ping:
            return 0;
        case Op::GetInstanceVersion: {
            out.resize(sizeof(u32));
            std::memcpy(out.data(), &api_version, sizeof(u32));
            return 0;
        }
        case Op::EnumerateInstanceExtensions: {
            const size_t max_items = kMaxQueryBytes / sizeof(ExtensionPropertyPayload);
            const size_t count = std::min(instance_exts.size(), max_items);
            out.resize(count * sizeof(ExtensionPropertyPayload));
            for (size_t i = 0; i < count; ++i) {
                ExtensionPropertyPayload p{};
                std::strncpy(p.name, instance_exts[i].extensionName, sizeof(p.name) - 1);
                p.spec_version = instance_exts[i].specVersion;
                std::memcpy(out.data() + i * sizeof(p), &p, sizeof(p));
            }
            return 0;
        }
        case Op::EnumeratePhysicalDevices: {
            out.resize(physical_handles.size() * sizeof(u64));
            if (!physical_handles.empty()) {
                std::memcpy(out.data(), physical_handles.data(), out.size());
            }
            return 0;
        }
        case Op::GetPhysicalDeviceProperties: {
            auto st = physicals.get(read_handle(in, in_size));
            if (!st) return -1;
            PhysicalDevicePropsPayload p{};
            p.api_version = st->props.apiVersion;
            p.driver_version = st->props.driverVersion;
            p.vendor_id = st->props.vendorID;
            p.device_id = st->props.deviceID;
            p.device_type = static_cast<u32>(st->props.deviceType);
            p.max_image_dimension_2d = st->props.limits.maxImageDimension2D;
            p.max_bound_descriptor_sets = st->props.limits.maxBoundDescriptorSets;
            p.max_push_constants_size = st->props.limits.maxPushConstantsSize;
            p.min_uniform_buffer_offset_alignment = st->props.limits.minUniformBufferOffsetAlignment;
            p.min_storage_buffer_offset_alignment = st->props.limits.minStorageBufferOffsetAlignment;
            std::strncpy(p.device_name, st->props.deviceName, sizeof(p.device_name) - 1);
            std::memcpy(p.pipeline_cache_uuid, st->props.pipelineCacheUUID, sizeof(p.pipeline_cache_uuid));
            out.resize(sizeof(p));
            std::memcpy(out.data(), &p, sizeof(p));
            return 0;
        }
        case Op::GetPhysicalDeviceQueueFamilies: {
            auto st = physicals.get(read_handle(in, in_size));
            if (!st) return -1;
            const size_t max_items = kMaxQueryBytes / sizeof(QueueFamilyPropsPayload);
            const size_t count = std::min(st->queues.size(), max_items);
            out.resize(count * sizeof(QueueFamilyPropsPayload));
            for (size_t i = 0; i < count; ++i) {
                QueueFamilyPropsPayload p{};
                p.queue_flags = st->queues[i].queueFlags;
                p.queue_count = st->queues[i].queueCount;
                p.timestamp_valid_bits = st->queues[i].timestampValidBits;
                p.min_image_transfer_granularity[0] = st->queues[i].minImageTransferGranularity.width;
                p.min_image_transfer_granularity[1] = st->queues[i].minImageTransferGranularity.height;
                p.min_image_transfer_granularity[2] = st->queues[i].minImageTransferGranularity.depth;
                std::memcpy(out.data() + i * sizeof(p), &p, sizeof(p));
            }
            return 0;
        }
        case Op::GetPhysicalDeviceMemoryProperties: {
            auto st = physicals.get(read_handle(in, in_size));
            if (!st) return -1;
            MemoryPropertiesPayload p{};
            p.memory_type_count = std::min<u32>(st->memory.memoryTypeCount, kMaxMemoryTypes);
            p.memory_heap_count = std::min<u32>(st->memory.memoryHeapCount, kMaxMemoryHeaps);
            for (u32 i = 0; i < p.memory_type_count; ++i) {
                p.memory_types[i].property_flags = st->memory.memoryTypes[i].propertyFlags;
                p.memory_types[i].heap_index = st->memory.memoryTypes[i].heapIndex;
            }
            for (u32 i = 0; i < p.memory_heap_count; ++i) {
                p.memory_heaps[i].size = st->memory.memoryHeaps[i].size;
                p.memory_heaps[i].flags = st->memory.memoryHeaps[i].flags;
            }
            out.resize(sizeof(p));
            std::memcpy(out.data(), &p, sizeof(p));
            return 0;
        }
        case Op::GetPhysicalDeviceFeatures: {
            auto st = physicals.get(read_handle(in, in_size));
            if (!st) return -1;
            PhysicalDeviceFeaturesPayload p{};
            // Pack the 55 VkBool32 fields of VkPhysicalDeviceFeatures into 64 bits.
            const auto* fields = reinterpret_cast<const VkBool32*>(&st->features);
            for (u32 i = 0; i < 55; ++i) {
                if (fields[i]) p.bitmask_lo |= (1ull << i);
            }
            out.resize(sizeof(p));
            std::memcpy(out.data(), &p, sizeof(p));
            return 0;
        }
        case Op::CreateDevice: {
            auto pd = physicals.get(read_handle(in, in_size));
            if (!pd) return -1;
            u32 qfam = 0;
            for (u32 i = 0; i < pd->queues.size(); ++i) {
                if (pd->queues[i].queueFlags & VK_QUEUE_GRAPHICS_BIT) {
                    qfam = i;
                    break;
                }
            }
            const float prio = 1.0f;
            VkDeviceQueueCreateInfo qci{};
            qci.sType = VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO;
            qci.queueFamilyIndex = qfam;
            qci.queueCount = 1;
            qci.pQueuePriorities = &prio;
            VkDeviceCreateInfo dci{};
            dci.sType = VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO;
            dci.queueCreateInfoCount = 1;
            dci.pQueueCreateInfos = &qci;
            VkDevice dev = VK_NULL_HANDLE;
            if (vkCreateDevice(pd->device, &dci, nullptr, &dev) != VK_SUCCESS || dev == VK_NULL_HANDLE) return -1;
            auto st = std::make_shared<LogicalDeviceState>();
            st->device = dev;
            st->queue_family = qfam;
            vkGetDeviceQueue(dev, qfam, 0, &st->queue);
            const u64 dh = devices.insert(std::move(st));
            if (!dh) {
                vkDestroyDevice(dev, nullptr);
                return -1;
            }
            out.resize(sizeof(u64));
            std::memcpy(out.data(), &dh, sizeof(u64));
            return 0;
        }
        case Op::DestroyDevice: {
            const u64 dh = read_handle(in, in_size);
            auto st = devices.get(dh);
            if (!st) return -1;
            devices.erase(dh);
            if (st->device != VK_NULL_HANDLE) {
                vkDeviceWaitIdle(st->device);
                vkDestroyDevice(st->device, nullptr);
            }
            return 0;
        }
        default:
            return -1;
        }
    }

    bool on_map_memory(u32, u64 size, u32& out_id, int& out_fd) override {
        if (!size || size > kMaxMemoryMapBytes || (size & 0xFFFull) != 0) return false;
        int fd = static_cast<int>(syscall(SYS_memfd_create, "pntvk-mem", MFD_CLOEXEC));
        if (fd < 0) return false;
        if (ftruncate(fd, static_cast<off_t>(size)) != 0) {
            ::close(fd);
            return false;
        }
        out_id = next_mem_id++;
        out_fd = fd;
        return true;
    }

    bool on_command(const Command& hdr, const u8* payload, u32 size) override {
        if (hdr.op == Op::Ping && size >= sizeof(SerialCmd)) {
            SerialCmd cmd{};
            std::memcpy(&cmd, payload, sizeof(cmd));
            if (header) {
                __atomic_store_n(&header->completed, cmd.serial, __ATOMIC_RELEASE);
                if (__atomic_load_n(&header->waiting, __ATOMIC_ACQUIRE) != 0) wake_all(&header->completed);
            }
            return true;
        }
        return true;
    }
};

}  // namespace

int main(int argc, char** argv) {
    if (argc > 1 && std::strcmp(argv[1], "--probe") == 0) {
        VulkanDaemon daemon;
        return daemon.init(true) ? 0 : 1;
    }
    if (argc > 1 && std::strcmp(argv[1], "--triangle") == 0) {
        VulkanDaemon daemon;
        if (!daemon.init(false) || daemon.physical_handles.empty()) return 1;
        auto first = daemon.physicals.get(daemon.physical_handles[0]);
        return first && run_triangle_test(first->device) ? 0 : 1;
    }

    constexpr int kCtlFd = 0;
    constexpr int kRingFd = 1;
    const size_t map_size = static_cast<size_t>(kHeaderBytes) + kRingSize;
    void* map = mmap(nullptr, map_size, PROT_READ | PROT_WRITE, MAP_SHARED, kRingFd, 0);
    if (map == MAP_FAILED) return 1;

    auto* header = reinterpret_cast<Header*>(map);
    VulkanDaemon daemon;
    daemon.header = header;
    header->version = kProtocolVersion;
    if (!daemon.init(false)) {
        __atomic_store_n(&header->lost, 1u, __ATOMIC_RELEASE);
        wake_all(&header->ready);
        munmap(map, map_size);
        return 1;
    }
    header->api_version = daemon.api_version;
    header->max_physical_devices = static_cast<u32>(daemon.physical_handles.size());
    __atomic_store_n(&header->ready, 1u, __ATOMIC_RELEASE);
    wake_all(&header->ready);

    RingView ring{reinterpret_cast<u8*>(map) + kHeaderBytes, kRingSize, &header->head, &header->tail};
    for (;;) {
        const int cr = serve_control_once(kCtlFd, daemon);
        if (cr < 0) break;
        const DispatchStatus rs = serve_ring_once(*header, ring, daemon, 64);
        if (rs == DispatchStatus::Malformed || rs == DispatchStatus::HandlerError) break;
        if (cr == 0 && rs == DispatchStatus::Empty) {
            pollfd p{kCtlFd, POLLIN, 0};
            (void)poll(&p, 1, 2);
            if (p.revents & (POLLHUP | POLLERR | POLLNVAL)) break;
        }
    }

    __atomic_store_n(&header->lost, 1u, __ATOMIC_RELEASE);
    wake_all(&header->completed);
    munmap(map, map_size);
    return 0;
}
