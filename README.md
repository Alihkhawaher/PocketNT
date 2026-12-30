<img src="site/icon.svg" width="96" height="96" alt="The PocketNT icon: the Android robot with a window in its body">

# PocketNT

> [!IMPORTANT]
> **This copy is no longer maintained. Please use the original project, [everettjf/PocketNT](https://github.com/everettjf/PocketNT).**
> PocketNT has matured, and our changes are part of it ([pull requests](https://github.com/everettjf/PocketNT/pulls?q=is%3Apr+author%3AAlihkhawaher)).
>
> [Download the official app](https://github.com/everettjf/PocketNT/releases/latest) · [pocketnt.com](https://pocketnt.com) · [Software that runs](https://pocketnt.com/software) ·
> Videos: [from the download of Windows to its desktop](https://youtu.be/SWrLO1bKi5s), [x64 programs](https://youtu.be/5ws9RY33JBY)
>
> What follows is kept as the source of our earlier builds.

> **This branch is a modified build of PocketNT 0.1.6, changed by Technlov (technlov.com) on 26 December 2026. It is not an official
> release.** It is the source of the app "PocketNT (Technlov)" 0.1.6.2: support for GPUs with Vulkan 1.1, smooth video in Chrome, the
> app in Arabic, and an Arabic Windows (24H2 tested, 26H2 not yet), all under the same license, GPL-3.0. The changes were offered to PocketNT from the branch `old-phones`. For the app itself
> go to [everettjf/PocketNT](https://github.com/everettjf/PocketNT). `pntd3d.dll` and `pntaudio.dll` in the app are those of PocketNT's
> release 0.1.2, whose source (`driver/umd`, `driver/audio`) is the same here; the rest is built from this branch, without
> `android:debuggable` and with the app id `com.pocketnt.app.test`, so that it installs beside the official app.

**Run Windows on ARM64 programs natively on Android.**

PocketNT is a user-mode NT kernel. It loads unmodified Windows programs and Microsoft's own DLLs
into ordinary Android processes, where they run directly on the phone's CPU, and it answers the
system calls they make. There is no virtual machine, no instruction translation and no JIT.

[![Watch the video on YouTube: PocketNT on a Pixel 10 Pro, from the download of Windows to its programs](site/images/video.jpg)](https://youtu.be/SWrLO1bKi5s)

![Explorer on a Pixel 10 Pro](site/images/explorer.jpg)

| Start | Window switcher |
| --- | --- |
| ![The Start menu](site/images/start.jpg) | ![The window switcher over Task Manager](site/images/switcher.jpg) |

![PowerShell on the desktop](site/images/powershell.jpg)

[Website](https://pocketnt.com) · [Discord](https://discord.gg/GJquA7AbEs) · [Telegram](https://t.me/pocketnt) · [Report a problem](https://github.com/everettjf/PocketNT/issues)

These pictures are from the app on a Pixel 10 Pro, with an English Windows.

## Status

PocketNT is young: 0.1.0 was its first public version, and many programs will not start yet.

It has been tested on one device, a Pixel 10 Pro, with Windows 11 Pro 26H2 (build 26300.10251)
and 24H2 (build 26100.4349), in English and in Simplified Chinese. We have no other phones to try it on, so this is where
[your report](https://github.com/everettjf/PocketNT/issues) helps most.

| Area | Works today |
| --- | --- |
| Phone | Setup on the phone alone, with the download of Windows; the app in English, Simplified Chinese and Arabic, touch, programs as Android windows, the phone's files as a drive |
| Desktop | Icons, wallpaper, Recycle Bin, drag and drop, and a clipboard shared with Android |
| Shell | PocketNT's own Start menu with search, taskbar, window switcher, notification area and notifications |
| Folders | Explorer's windows: browse, copy, move, rename, delete, undo, properties, Control Panel |
| Programs | Notepad, Registry Editor, Task Manager, Character Map, 7-Zip, PuTTY, Notepad++, Microsoft Edge |
| Frameworks | .NET Framework 4.8 with WinForms and WPF, PowerShell 5, management consoles such as Services and Event Viewer |
| Installers | Windows Installer packages (MSI), with their entries in Start and in the list of programs |
| Command line | `cmd.exe` and many of the System32 console tools, in a console window or over adb |
| System | A user account that logs on, services, `lsass`, local RPC and COM, the phone's time zone |
| Network | Sockets, DNS, HTTPS and `ping` |
| Graphics | Direct3D 11 on the phone's GPU through Vulkan; Direct2D, DirectWrite and DirectComposition; Direct3D 9 and 12 on the processor |
| Sound | Programs play and record through Android's audio |

PocketNT runs ARM64 programs only, by design: x86 and x64 programs are not a goal. Many programs
have an ARM64 version to download.

Not supported yet: Store and other packaged apps (the Windows 11 Start menu, taskbar and Settings are
such apps), printing, AAC sound, and Windows' own firewall and task scheduler. The
[roadmap](docs/roadmap.md) says what comes next and lists the known limits.

**On security.** Programs run with the rights of the Android app that hosts them, and nothing more.
Inside, PocketNT does not enforce Windows' own boundaries: file permissions, restricted tokens and app
containers are kept but not checked. A browser's sandbox starts, but protects less than it does on
Windows. Do not use PocketNT to open what you do not trust.

## Install

You need an arm64 phone or tablet with Android 12 or later, about 13 GB of free space, and a license for Windows 11. Android's
settings say which version it is, under *About phone*. Phones with memory pages of 16 KB cannot run Windows; the app says so when it starts.
The app contains no Windows files; it gets them from Microsoft.

1. Download the APK from the [releases](https://github.com/everettjf/PocketNT/releases) and open it on the phone.
   Android asks first whether your browser may install apps.
2. Choose the language of Windows, English or Simplified Chinese, and accept Microsoft's terms.
3. Tap *Download and install*. The app downloads Windows from Microsoft's server, 6.4 GB, checks it and installs it. You can
   use other apps meanwhile, and a download that was interrupted goes on where it stopped.

If you would rather download on a computer, *Copy link* has the address, and *Choose file* takes the file.
[The Windows image](docs/windows-image.md) has the details.

The first start of the desktop takes longer, since Windows creates its accounts then.

## Use

- **Touch.** A tap is a click. One finger scrolls, or drags a title bar. A long press is a right click, and
  a long press and then a move drags. Two fingers zoom, move the picture, and scroll; two fingers' tap is a right
  click too.
- **Keyboard.** It appears when you tap where text goes, in Edge too, with a row for Esc, Tab, Ctrl, Alt and other keys above it.
- **The bar.** The handle at the left edge opens it: the keyboard, a window of its own, a shortcut, the phone's
  storage, installing Windows again, the log, and help and feedback.
- **Reports.** *Help and feedback* → *Report a problem* shows a report about the phone and the last start of Windows, to copy
  into an issue. Nothing is sent by itself.
- **New versions.** Once a day the app asks GitHub whether there is a new PocketNT. GitHub sees that request like a visit to its
  website; nothing about you or the phone is added to it. *Help and feedback* → *Check for a new version* turns it off.
- **Windows of their own.** *Window of its own* turns a program's window into an Android window, with its own card
  among the recent apps. *Add to Home screen* makes an icon that starts the program that way.
- **Files.** *Phone storage* asks Android for access and gives Windows the phone's files as drive D:. Without it,
  files can be opened in PocketNT from other apps, and handed to them with *Open in Android* and
  *Share with Android* in Explorer's menu.
- **Displays, mouse, keyboard.** The desktop takes the size of its window, also on another display. With a
  keyboard: Alt+Tab, Ctrl+Shift+Esc, and the Windows key with E, R, D, M, S, N, Tab and the arrows. Android may
  keep the Windows key for itself.
- **Start** searches: type a program's name, in English or in the language of Windows. Its power button shuts
  Windows down or restarts it.
- **Install Windows again** gives you a new Windows, in another language if you like. What is on the desktop and in
  Documents, Downloads, Pictures, Music and Videos stays; programs and settings go.
- Windows keeps running when you leave the app. The notification leads back to it, or turns it off.

## How it works

![PocketNT's architecture, from top to bottom: unmodified ARM64 programs; Windows' own DLLs; system calls, caught with seccomp; PocketNT with its kernel, drivers and shell; Android with the Linux kernel, Vulkan and AAudio](docs/images/architecture.svg)

- **Loading.** PocketNT maps `ntdll.dll` and the program, sets up what Windows would, and lets
  Microsoft's own loader do the rest.
- **System calls.** Each `svc` instruction in Windows code raises a signal, and PocketNT serves the
  call. It reads the call numbers from the DLLs at start, so it is not tied to one Windows build.
- **Processes.** Every Windows process is an Android process. Windows, registry changes and shared
  kernel objects live in memory that all of them map.
- **Memory.** The DLLs that programs have in common are in the phone's memory once.
- **Shell.** The desktop's icons and folder windows are Microsoft's code. Start, the taskbar and
  notifications are a small program of PocketNT's own.
- **Graphics.** Microsoft's Direct3D runtime loads PocketNT's display driver, which draws with the
  phone's Vulkan driver. Without a GPU, Microsoft's software renderer (WARP) takes over.

[docs/architecture.md](docs/architecture.md) goes through each part.

## Documentation

- [The Windows image](docs/windows-image.md): where to get it, which files work
- [Architecture](docs/architecture.md): how each part works
- [Development](docs/development.md): build, run from a shell, debug, test
- [Roadmap](docs/roadmap.md): what is done, what comes next, known limits
- [Changelog](CHANGELOG.md)
- [Contributing](CONTRIBUTING.md) and [security](SECURITY.md)

## Clean room

PocketNT is original work, written from public documentation, public structure layouts, and
observation of what Windows programs ask for at run time. It contains no Microsoft code.

## Thanks

To [iDroid](https://github.com/tiann/iDroid), which runs iOS on Android. It showed that another system's programs can run
natively on a phone, on a kernel made for them, and gave us the idea for PocketNT. The code here is our own.

## License

[GPL-3.0](LICENSE). You may use, study, change and share PocketNT; what you distribute that is built on it has to be
under the same license, with its source. The license covers PocketNT only. Windows and the programs you run have
their own.

PocketNT is an independent project, not affiliated with or endorsed by Microsoft or Google. Windows is a trademark of
Microsoft, Android of Google.

The Android robot in the icon is reproduced or modified from work created and shared by Google and used according to
terms described in the [Creative Commons 3.0 Attribution License](https://creativecommons.org/licenses/by/3.0/).
