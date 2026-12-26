package com.pocketnt.app;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The Windows desktop, and before there is one, its setup. */
public final class MainActivity extends PanelActivity {
    private Setup setup;
    private volatile StartView start;  // over everything while the app starts
    private long firstFrame;
    private volatile boolean seen;       // the desktop, since the session was started

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        boolean fresh = state == null && !session.running();
        session.attach(this);
        pretend(getIntent());
        // `adb shell am start -S -n com.pocketnt.app/.MainActivity --ez import true`
        // (re)imports a pushed rootfs.tar, replacing an installed root.
        boolean reimport = getIntent().getBooleanExtra("import", false) && session.kernel.importTar().isFile();
        session.kernel.tidy();
        if (session.kernel.installed() && !reimport) {
            showDesktop();
        } else {
            session.kernel.killStrays();
            showSetup(reimport, false);
        }
        if (fresh) {
            StartView v = new StartView(this);
            addContentView(v, new ViewGroup.LayoutParams(-1, -1));
            if (setup != null) v.ready();
            else start = v;
        }
        if (setup != null) main.postDelayed(() -> {
            if (!isDestroyed()) Updates.look(this);
        }, 5000);
    }

    /** The desktop can be seen once something is on it; a black one counts after a while. */
    @Override
    public void onFrame(Bitmap frame) {
        super.onFrame(frame);
        if (seen || session.hasShell()) return;
        long now = SystemClock.uptimeMillis();
        if (firstFrame == 0) firstFrame = now;
        boolean seen = now - firstFrame > 3000;
        synchronized (frame) {
            for (int i = 1; i < 8 && !seen; i++)
                seen = (frame.getPixel(frame.getWidth() * i / 8, frame.getHeight() / 2) & 0xFFFFFF) != 0;
        }
        if (seen) seen();
    }

    /** With a shell, the desktop is there when its taskbar is. */
    @Override
    public void onShell() {
        if (!seen) seen();
    }

    private void seen() {
        seen = true;
        session.kernel.hasDesktop();
        main.postDelayed(this::onSeen, 200);  // it draws itself first
    }

    /** The desktop is there: time for what the user should know. */
    private void onSeen() {
        main.removeCallbacks(tooLong);
        StartView v = start;
        if (v != null) v.ready();
        start = null;
        main.postDelayed(() -> {
            if (isDestroyed() || panel == null) return;
            SharedPreferences prefs = getSharedPreferences("app", MODE_PRIVATE);
            String told = Gpu.name();
            if (Gpu.fits() || told.equals(prefs.getString("told of gpu", null))) {
                Updates.look(this);
                return;
            }
            prefs.edit().putString("told of gpu", told).apply();
            new AlertDialog.Builder(this).setTitle(R.string.gpu_title).setMessage(R.string.gpu_about)
                    .setPositiveButton(R.string.next, null)
                    .setNeutralButton(R.string.help_report, (d, w) -> Report.show(this)).show();
        }, 2000);
    }

    /** No desktop yet. On a slow phone the first start takes its time, so this only asks. */
    private final Runnable tooLong = this::askToWait;

    private void askToWait() {
        if (isDestroyed() || seen || !session.running()) return;
        if (!isShown()) {  // nothing is drawn while nobody looks
            main.postDelayed(tooLong, PATIENCE);
            return;
        }
        AlertDialog d = new AlertDialog.Builder(this).setTitle(R.string.slow_title).setMessage(R.string.slow_about)
                .setCancelable(false)
                .setPositiveButton(R.string.slow_wait, (x, w) -> main.postDelayed(tooLong, PATIENCE))
                .setNeutralButton(R.string.help_report, null).show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> Report.show(this));
    }

    private static final int PATIENCE = 60000;

    @Override
    protected void onResume() {
        super.onResume();
        if (seen) Updates.look(this);
        if (!askedForStorage) return;
        askedForStorage = false;
        if (Environment.isExternalStorageManager() && panel != null && session.running() && !session.kernel.hasDriveD())
            new AlertDialog.Builder(this).setMessage(R.string.drive_about)
                    .setPositiveButton(R.string.drive_restart, (d, w) -> restart())
                    .setNegativeButton(R.string.later, null).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        main.removeCallbacks(tooLong);
        if (setup != null) setup.cancel();
        session.detach(this);
    }

    // ---- Setup ----

    /** `again` replaces the Windows there is, and can still go back to it. */
    private void showSetup(boolean reimport, boolean again) {
        setup = new Setup(this, session.kernel, () -> {
            setup = null;
            showDesktop();
            if (!Environment.isExternalStorageManager()) askForStorage();
        }, !again ? null : () -> {
            setup = null;
            showDesktop();
        });
        panel = null;
        bar = null;
        setContentView(setup.view());
        if (reimport) setup.importTar();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == Setup.PICK && result == RESULT_OK && data != null && data.getData() != null && setup != null)
            setup.picked(data.getData());
    }

    // ---- The desktop ----

    private void showDesktop() {
        showPanel();
        barButton(R.string.bar_keyboard, () -> panel.toggleKeyboard());
        barButton(R.string.bar_programs, () -> Programs.show(this, session.kernel.root()));
        barButton(R.string.bar_own_window, this::popOut);
        barButton(R.string.bar_shortcut, () -> {
            Session.Window w = session.frontWindow();
            if (w == null) Toast.makeText(this, R.string.no_window, Toast.LENGTH_SHORT).show();
            else ProgramActivity.makeShortcut(this, w);
        });
        View storage = barButton(R.string.bar_storage, this::askForStorage);
        storage.setVisibility(Environment.isExternalStorageManager() ? View.GONE : View.VISIBLE);
        barButton(R.string.bar_features, () -> Services.show(this));
        barButton(R.string.bar_again, () -> showSetup(false, true));
        barButton(R.string.bar_log, this::showLog);
        barButton(R.string.help, () -> Help.show(this));
        // Once the view has its size, so the display can match it.
        String first = program(getIntent());
        panel.post(() -> launch(first, () -> receive(getIntent())));
    }

    /** The window in front becomes an Android window. */
    private void popOut() {
        Session.Window w = session.frontWindow();
        if (w == null) Toast.makeText(this, R.string.no_window, Toast.LENGTH_SHORT).show();
        else session.bringUp(this, w.hwnd);
    }

    @Override
    protected Link link() {
        return session.link();
    }

    @Override
    protected void onSize() {
        if (panel == null) return;
        int[] size = isShown() ? desktopSize() : new int[] {0, 0};
        session.showDesktop(size[0], size[1], edge());
    }

    /** Ends Windows and starts it again. */
    void restart() {
        session.stop();
        launch(null);
    }

    /** An entry of a list: what it is, and below in small letters more about it. */
    static CharSequence twoLines(String first, String second) {
        SpannableString s = new SpannableString(first + "\n" + second);
        s.setSpan(new RelativeSizeSpan(0.75f), first.length() + 1, s.length(), 0);
        return s;
    }

    /** Has Windows run, and starts a program if there is one to start. */
    void launch(String program) {
        launch(program, null);
    }

    private void launch(String program, Runnable then) {
        Gpu.ask(this, () -> {
            if (isDestroyed() || panel == null || !start(program)) return;
            if (then != null) then.run();
        });
    }

    private boolean start(String program) {
        int[] size = desktopSize();
        try {
            onSize();
            if (!session.running()) {
                seen = false;
                firstFrame = 0;
                main.removeCallbacks(tooLong);
                main.postDelayed(tooLong, PATIENCE);
            } else if (!seen && session.kernel.desktopSeen()) {
                seen();  // by another one of us
            }
            session.start(Math.max(size[0], 640), Math.max(size[1], 400), desktopDpi());
        } catch (IOException e) {
            leaveStart();
            showLost(R.string.not_started, e.getMessage(), Kernel.unfit(this) == null ? () -> launch(null) : null);
            return false;
        }
        panel.attach(session.link(), desktopDpi());
        // What is on the display already does not come again by itself.
        if (session.link().frame() != null) panel.show(session.link().frame());
        if (hasWindowFocus()) session.link().focus();
        if (program != null) session.link().start(program);
        askForNotifications();
        return true;
    }

    private void leaveStart() {
        main.removeCallbacks(tooLong);
        StartView v = start;
        if (v != null) v.ready();
        start = null;
    }

    /** Once: the notification that leads back to Windows, and turns it off. */
    void askForNotifications() {
        SharedPreferences prefs = getSharedPreferences("app", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT < 33 || prefs.getBoolean("asked for notifications", false)
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        prefs.edit().putBoolean("asked for notifications", true).apply();
        requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 2);
    }

    void onLost(String why) {
        leaveStart();
        showLost(R.string.lost_title, why, () -> launch(null));
    }

    /** Back hides the bar; without it, it leaves the app with Windows still running. */
    @Override
    public void onBackPressed() {
        if (bar != null && bar.getVisibility() == View.VISIBLE) bar.setVisibility(View.GONE);
        else if (setup != null && setup.goBack()) return;
        else if (setup != null && setup.working() || session.running()) moveTaskToBack(true);
        else finish();
    }

    // ---- Files from and to other apps ----

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (panel == null) return;  // still setting up
        String program = program(intent);
        launch(program, () -> receive(intent));
    }

    /** A program to start: for development only, as any app could ask for it. */
    private String program(Intent intent) {
        boolean debug = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        String alone = debug ? intent.getStringExtra("own") : null;
        if (alone != null) startActivity(ProgramActivity.starter(this, alone));
        return debug ? intent.getStringExtra("run") : null;
    }

    /** For development only: how it is on another phone, or with another version. */
    private void pretend(Intent intent) {
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) == 0) return;
        Gpu.pretend = intent.getStringExtra("gpu");
        Updates.pretendCurrent = intent.getStringExtra("version");
        Updates.pretendLatest = intent.getStringExtra("latest");
    }

    private void receive(Intent intent) {
        if ((intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;  // done before
        String action = String.valueOf(intent.getAction());
        List<Uri> files = new ArrayList<>();
        switch (action) {
            case Intent.ACTION_VIEW:
                if (intent.getData() != null) files.add(intent.getData());
                break;
            case Intent.ACTION_SEND: {
                Uri one = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if (one != null) files.add(one);
                else if (text != null) {
                    session.link().clipboard(text.toString());
                    Toast.makeText(this, R.string.text_brought, Toast.LENGTH_LONG).show();
                }
                break;
            }
            case Intent.ACTION_SEND_MULTIPLE: {
                List<Uri> some = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                if (some != null) files.addAll(some);
                break;
            }
            default:
        }
        files.removeIf(java.util.Objects::isNull);
        setIntent(new Intent());
        if (files.isEmpty()) return;
        boolean open = action.equals(Intent.ACTION_VIEW);
        String name = WindowsFiles.nameOf(this, files.get(0));
        if (!open || WindowsFiles.harmless(name)) {
            bring(files, open);
            return;
        }
        // Another app can send a program here without the user's doing.
        new AlertDialog.Builder(this).setTitle(getString(R.string.open_title, name))
                .setMessage(R.string.open_about)
                .setPositiveButton(R.string.open_button, (d, w) -> bring(files, true)).setNegativeButton(R.string.cancel, null).show();
    }

    private void bring(List<Uri> files, boolean open) {
        Link to = session.link();
        boolean driveD = session.kernel.hasDriveD();
        new Thread(() -> {
            try {
                String last = null;
                for (Uri f : files) last = WindowsFiles.bring(this, f, driveD);
                to.start("pntshell.exe\t" + (open ? "run" : "show") + "\t" + last);
            } catch (IOException e) {
                main.post(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }, "pocketnt-files").start();
    }

    private boolean askedForStorage;

    private void askForStorage() {
        new AlertDialog.Builder(this).setTitle(R.string.bar_storage)
                .setMessage(R.string.storage_about)
                .setPositiveButton(R.string.storage_allow, (d, w) -> {
                    askedForStorage = true;
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:" + getPackageName())));
                    } catch (ActivityNotFoundException e) {
                        startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                    }
                })
                .setNegativeButton(R.string.storage_not_now, null).show();
    }
}
