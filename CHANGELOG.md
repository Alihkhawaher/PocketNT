# Changelog

## Technlov 0.1.7

A modified build of PocketNT 0.1.4, not an official release. Tested with Windows 11 24H2.

- **Get programs**: Google Chrome, VLC, Notepad++ and 7-Zip are installed with one tap, from their makers' own sites, also where
  the installer is a program for Intel processors.
- **Windows features**: choose what Windows does beside running programs, by what it is good for. What is off starts no services.
- The app in Arabic. Windows 11 24H2 beside 26H2, and an Arabic Windows: titles and menus join their letters and run from right to left.
- Printing's and network discovery's services start.
- **Google Chrome starts maximized**, and on processors before ARMv8.3 JavaScript no longer crashes. Without a GPU it drew one
  picture in two seconds; now a composed frame gives its place in the queue back.
- The taskbar goes away while a program fills the whole screen, as a video in full screen does.
- **VLC works as it comes.** The GPU driver speaks Direct3D 11.1 and has the video interface, which video players ask for; it
  decodes no video yet, so they do that on the processor. And VLC's window opens to the size of the video.
- Programs made with Qt, VLC among them, no longer show half-size letters with wide gaps.
- **Windows keeps the user's own folder.** After a program such as Edge had loaded the profile, Windows went on with a temporary one:
  File Explorer said that `C:\Users\TEMP\Desktop` is unavailable, and what programs saved could be lost. A Windows that has it is
  put right at its next start, with what programs have saved in the temporary folders.
- **Video is smoother**: with the GPU, YouTube in Chrome shows 27 to 30 of 30 pictures a second at 480p on a Galaxy A71 5G (24H2). Programs find
  the display through DXGI and are told when its next picture begins, and windows are put together beside the program that draws.
- **The time costs little**: programs read the performance counter from the processor, without a system call.
- The keyboard has more time to come by itself after a tap on a text field, for slower phones.

## 0.1.4

The GPU of more phones. Until now Direct3D 11 was drawn by the GPU only on phones with a PowerVR like the Pixel 10's; on others the
processor drew everything.

- **Adreno** (Snapdragon), by [@yuzi0915](https://github.com/yuzi0915), who tried it on an Adreno 840.
- **Xclipse** (Exynos 2200 and later). [@BaranBey1331](https://github.com/BaranBey1331) and
  [@zmxnpquryet-gif](https://github.com/zmxnpquryet-gif) found out what these drivers need, on an Xclipse 940.
- **Mali**, on new phones and old ones.
- **Phones whose driver has only Vulkan 1.1**, by [@Alihkhawaher](https://github.com/Alihkhawaher), who tried it on a Mali-G76.
- Text is sharp on these phones too, since Windows draws at the DPI of the screen where the GPU can be used.
- If pictures are wrong with the GPU: *Help and feedback* → *Pictures wrong? Draw without the GPU*. Please also report it there.

We have none of these phones. What they need was tried on a Pixel that does without the same things, where all 41 test
scenes look as they should; whether each phone's own driver does its part, only its users can tell. The app checks the
GPU before it uses it, and the processor still draws where the check fails.

## 0.1.3

The current Windows, more programs, sharp text, and less waiting.

**Programs**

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
    Paint.NET does not start;
  - files can have a second name (hard links); Android does not let apps make them, so there it is a copy.
- Installers take less time in folders with thousands of files.

**Windows**

- **Windows 11 26H2** (build 26300.10251) is what the app installs now, in English or Simplified Chinese. 24H2 is no longer offered
  or tested. One that is installed goes on working, and *Install Windows again* replaces it with 26H2: files in Documents, on the
  desktop and in the other folders of the user stay, programs have to be installed again. If the file of 24H2 is still in
  Download/PocketNT, you can delete it.
- Programs are told the version of the Windows that is installed.

**On the phone**

- **Sharp text.** Windows draws at the DPI of the phone's screen, in the steps it has itself (175 % on a Pixel 10 Pro), and a
  pixel of its is one of the screen. Before, the app enlarged a picture of 96 DPI. Programs that do not
  know about DPI draw at it as well, as far as Windows does it for them; their own pictures and distances stay small.
  Without a GPU that fits, everything stays at 96 DPI, as the processor has to draw every pixel.
- **The keyboard comes by itself in Edge** and other programs that draw their own caret: PocketNT looks for it in the picture
  after a tap. It goes again when the caret does.
- **PowerShell starts in 2 seconds** on a Pixel 10 Pro instead of 9, and other .NET programs start faster too. Windows has the
  libraries of .NET compiled for the phone's processor once after its setup; PocketNT now lets it do that. It
  happens in the background, behind everything else, some minutes after the desktop first came, and takes 220 MB.
- **Less power** while nothing happens, and much less while the desktop is not on the screen.
- **Edge ends when its last window closes**, instead of leaving some forty processes in memory.
- Programs that ask to run behind the others (idle and below normal priority) do.

**Fixed**

- On **Android 12** the app closed by itself when Windows was to start. The build now checks that the app calls
  nothing that Android 12 does not have.
- On phones with **Linux 4.14 to 4.16** (many with Android 12) no program could start, with `status 0xc0000145,
  parameters ffffffffc0000017` in PocketNT's log.
- The app could close by itself when a finger was already down as the desktop appeared (reported on a Xiaomi 14).
- A program, or all of them, could stop for good when a process ended at the wrong moment. A lock that processes share was taken
  and its holder noted in two steps; whoever was killed in between left it locked by nobody.
- A program could now and then hang, and hold up all others, when two of its threads closed the same shared object.
- When a program closed a pipe or socket that it was still reading from, the end of that request could be written into memory
  that was in use for something else by then.
- Programs with a current .NET crashed now and then while it cleaned up memory.
- A program that shows an animation through DirectComposition could stop for good.
- Edge's window could have black sides, and translucent windows had a yellow tint.

**Tests**

- They can run as on a phone with an older Linux (`OLD_LINUX=1 scripts/test_device.sh`), run a program at 200 %, tap into a field
  whose caret the program draws, and see a crash of the program itself.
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
