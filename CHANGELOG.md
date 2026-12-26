# Changelog

## Unreleased

Tried on a Galaxy A71 5G (Exynos 980, Mali-G76, Android 13, Linux 4.19) with Windows 11 24H2.

- **The GPU draws on phones whose driver has only Vulkan 1.1**, and where it cannot export memory.
- **Google Chrome starts**, also maximized, and on processors before ARMv8.3 JavaScript no longer crashes.
- **Video is smooth**: YouTube in Chrome loses hardly a picture at 480p on that phone, where it showed one in two seconds without
  the GPU. Programs find the display through DXGI and are told when its next picture begins, a frame gives its place in the queue back, and
  windows are put together beside the program that draws.
- The app in Arabic too, from right to left. An English Windows shows and types Arabic.
- The keyboard has more time to come by itself after a tap on a text field, for slower phones.
- The taskbar goes away while a program fills the whole screen, as a video in full screen does.
- **The time costs little**: programs read the performance counter from the processor, without a system call.

## 0.1.6

More programs.

- **[A list of programs that work](docs/programs.md)**, with where to get each and how to install it. 19 of them are started or used
  with every version from now on. New are Firefox, Visual Studio Code, LibreOffice, Paint.NET, HandBrake, VLC, SumatraPDF,
  WinMerge, Git, Node.js with npm, Python, PowerShell 7, Neovim, Edit and ImageMagick.
- What they needed:
  - programs that other programs start are told Windows 10 as well, and what their manifests say of Windows versions they know;
  - programs that bring a newer copy of Windows' core messaging library, such as Firefox, start;
  - installers that ask the registry for the processor find `ARM64`, and choose the right files;
  - a program can open another that has just ended, as Git does;
  - sockets sort addresses and say which there are, so that Windows' own HTTP and certificate checks work;
  - window stations and desktops of a program's own;
  - Windows' colour profiles are installed. A Windows that is there already gets them with *Install Windows again*; without them,
    Paint.NET does not start.
- Installers take less time in folders with thousands of files.
- Fixed: when a program closed a pipe or socket that it was still reading from, the end of that request could be written into memory
  that was in use for something else by then. Firefox crashed or hung now and then because of it, and others may have.
- Fixed: translucent windows had a yellow tint.
- Fixed: with 26H2, programs that draw on their window's frame had a black title bar.
- Fixed: the smoke tests of programs missed a crash of the program itself.

## 0.1.5

Faster, and lighter on the phone.

- **PowerShell starts in 2 seconds** on a Pixel 10 Pro instead of 9, and other .NET programs start faster too. Windows has the
  libraries of .NET compiled for the phone's processor once after its setup; PocketNT now lets it do that. It
  happens in the background, behind everything else, some minutes after the desktop first came, and takes 220 MB. A Windows that is
  installed gets it with the update.
- **Less power** while nothing happens, and much less while the desktop is not on the screen.
- **Edge ends when its last window closes**, instead of leaving some forty processes in memory.
- Programs that ask to run behind the others (idle and below normal priority) do.
- Files can have a second name (hard links); Android does not let apps make them, so there it is a copy.
- Fixed: a program could now and then hang, and hold up all others, when two of its threads closed the same shared object.

## 0.1.4

Easy to read, easy to type.

- **Sharp text.** Windows draws at the DPI of the phone's screen, in the steps it has itself (175 % on a Pixel 10 Pro), and a
  pixel of its is one of the screen. Before, the app enlarged a picture of 96 DPI. Programs that do not
  know about DPI draw at it as well, as far as Windows does it for them; their own pictures and distances stay small.
- Without a GPU that fits, everything stays at 96 DPI, as the processor has to draw every pixel.
- **The keyboard comes by itself in Edge** and other programs that draw their own caret: PocketNT looks for it in the picture
  after a tap. It goes again when the caret does.
- Fixed: the app could close by itself when a finger was already down as the desktop appeared (reported on a Xiaomi 14).
- Fixed: Edge's window could have black sides.
- The tests run a program at 200 % too, and tap into a field whose caret the program draws.

## 0.1.3

The current Windows.

- **Windows 11 26H2** (build 26300.10251) is what the app installs now, in English or Simplified Chinese. 24H2, which Microsoft
  no longer updates, is the other choice, and smaller to download.
- A Windows 24H2 that is installed goes on working. To move to 26H2, use *Install Windows again*: files in Documents, on the
  desktop and in the other folders of the user stay, programs have to be installed again.
- Programs are told the version of the Windows that is installed.
- Fixed: a program that shows an animation through DirectComposition could stop for good.
- Fixed: on **Android 12** the app closed by itself when Windows was to start. The build now checks that the app calls
  nothing that Android 12 does not have.
- Fixed: on phones with **Linux 4.14 to 4.16** (many with Android 12) no program could start, with `status 0xc0000145,
  parameters ffffffffc0000017` in PocketNT's log. The tests can run as on such a phone: `OLD_LINUX=1 scripts/test_device.sh`.
- Installed and tested on a third Android: version 12, in an emulator.

## 0.1.2

For those who could not install it, and so that what works stays that way.

- **Android 11 and older** said "There was a problem parsing the package" and no more. Now the app can be installed there, and
  says that it needs Android 12. Windows still needs Android 12 or later.
- Installed and tested on a second Android: version 15, in an emulator, without a GPU that PocketNT can use. Windows installs
  and starts, and Edge runs, drawn by the processor.
- The tests now watch the app itself: starting Windows, programs in windows of their own, whether Edge stays open, starting
  without the GPU, and starting again after Windows was killed. Faults of the kernel in any program make them fail.
- The report says more clearly why a GPU does not fit.

## 0.1.1

For other phones than the one PocketNT was made on: it says what is wrong, and helps to report it.

- **A GPU that does not fit is no obstacle.** The app tries the phone's GPU before Windows starts. If the driver lacks something,
  crashes or hangs, the processor draws instead, and the app says so once. The desktop and ordinary programs work as before;
  programs that use Direct3D are slower.
- **A report about the phone.** *Report a problem* shows what a report says: phone, GPU, how Windows started and ended, and the
  log, without the names of your files. It goes nowhere until you copy or share it.
- **Reasons instead of a blank screen.** When Windows does not start, stops, or takes very long, the app says why as far as it
  knows. A phone with 16 KB memory pages, on which Windows cannot run, is told before the download.
- **New versions.** Once a day the app asks GitHub whether there is one, and leads to the download. This can be turned off in
  *Help and feedback*.
- The taskbar and the desktop keep clear of the screen's round corners.
- The start animation is half as big and stays until the taskbar is there. The setup is blue.
- Fixed: Microsoft Edge could close by itself a few seconds after it started, and was missing from Start.
- Fixed: the desktop stayed black after going back from *Install Windows again*.

## 0.1.0

The first public version.

- **Windows programs on Android, natively.** A user-mode NT kernel runs unmodified ARM64 programs and Microsoft's own DLLs in
  ordinary Android processes: no virtual machine, no translation, no JIT.
- **Setup on the phone.** The app downloads Windows 11 Pro 24H2 for Arm from Microsoft, in English or Simplified Chinese, checks
  it and installs it. Interrupted downloads go on where they stopped. Windows can be installed again without losing your files.
- **A desktop.** Explorer's icons and folder windows, with PocketNT's own Start menu, taskbar, window switcher and
  notifications.
- **Programs.** Notepad, Registry Editor, Task Manager, 7-Zip, Notepad++, PuTTY, Microsoft Edge, PowerShell, .NET Framework
  programs, MSI packages.
- **Graphics and sound.** Direct3D 11 on the phone's GPU through Vulkan; Direct2D, DirectWrite, Direct3D 9 and 12; sound in and
  out.
- **Made for a phone.** Touch, the on-screen keyboard, programs as Android windows of their own, the phone's files as drive D:.
- The app is in English and Simplified Chinese. Its help menu leads to Discord, Telegram and the list of issues.

[Known limits](docs/roadmap.md#known-limits)
