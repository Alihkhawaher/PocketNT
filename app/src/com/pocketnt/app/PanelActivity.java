package com.pocketnt.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.RoundedCorner;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/** What the desktop and the windows of single programs have in common: the panel, its bar and the keys. */
abstract class PanelActivity extends Activity implements Link.Listener {
    protected Session session;
    protected PanelView panel;
    protected LinearLayout bar;
    protected final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown;
    private static boolean keepsCrashes;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        session = Session.get(this);
        if (!keepsCrashes) Report.keepCrashes(getApplicationContext());
        keepsCrashes = true;
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::onBackPressed);
        }
    }

    boolean isShown() {
        return shown;
    }

    @Override
    protected void onStart() {
        super.onStart();
        shown = true;
        if (panel != null) panel.post(this::onSize);
    }

    @Override
    protected void onStop() {
        super.onStop();
        shown = false;
        onSize();
    }

    /** The panel has another size, or is seen again or no more. */
    protected abstract void onSize();

    /** Where this activity's input goes, null while there is nothing. */
    protected abstract Link link();

    /** The clipboard may only be read while the window has the focus. */
    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (panel == null) return;
        if (!focused) {
            panel.releaseKeys();
            return;
        }
        session.nowAt(this);
        session.sendClipboard();
        if (link() != null) link().focus();
    }

    /** How large Windows shows things: on a phone's screen about twice as large as on a monitor, so that they can be touched. */
    private float scale() {
        if ((getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_DESK) return 1;
        return Math.max(1, getResources().getDisplayMetrics().density / 1.4f);
    }

    /** The DPI for Windows, in the steps it has itself, so that a pixel of its is one of the screen: text is sharp then. */
    protected int desktopDpi() {
        int running = session.dpi();
        if (running <= 0) Gpu.decide(this);
        if (running <= 0 && Gpu.unfit()) return 96;  // the CPU draws everything: fewer pixels matter more than sharp ones
        return running > 0 ? running : Math.min(480, 24 * (int) (4 * scale() + 0.25f));
    }

    /** Windows' pixels for the panel. */
    protected int[] desktopSize() {
        int w = panel.getWidth(), h = panel.getHeight();
        if (w <= 0 || h <= 0) return new int[] {0, 0};
        float each = Math.max(1, scale() * 96 / desktopDpi());
        if (each < 1.2f) each = 1;  // things are a little larger or smaller, but sharp
        return new int[] {Math.max(320, Math.round(w / each)), Math.max(320, Math.round(h / each))};
    }

    /**
     * How far from the sides things have to stay, in Windows' pixels, so that the round corners of the screen do not
     * cut the clock, Start or a window's buttons. 0 on a screen, or in a part of it, that has none.
     */
    protected int edge() {
        WindowInsets in = panel.getRootWindowInsets();
        int[] size = desktopSize();
        if (in == null || size[0] <= 0) return 0;
        double r = 0, scale = panel.getWidth() / (double) size[0];
        for (int at : new int[] {RoundedCorner.POSITION_TOP_LEFT, RoundedCorner.POSITION_TOP_RIGHT,
                RoundedCorner.POSITION_BOTTOM_LEFT, RoundedCorner.POSITION_BOTTOM_RIGHT}) {
            RoundedCorner c = in.getRoundedCorner(at);
            if (c != null) r = Math.max(r, c.getRadius() / scale);
        }
        // The lowest line of the clock is 8 pixels above the edge, and the taskbar leaves 12 beside it anyway, at 96 DPI.
        double unit = desktopDpi() / 96.0, up = Math.max(0, r - 8 * unit);
        return (int) Math.max(0, Math.ceil(r - Math.sqrt(r * r - up * up) - 12 * unit));
    }

    // ---- The panel ----

    protected void showPanel() {
        FrameLayout frame = new FrameLayout(this);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);  // the bar is at the left edge in every language
        frame.setBackgroundColor(Color.BLACK);
        panel = new PanelView(this);
        frame.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        panel.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) onSize();
        });

        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(dp(6), dp(6), dp(6), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xD00A1530);
        bg.setCornerRadius(dp(12));
        bar.setBackground(bg);
        bar.setVisibility(View.GONE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.CENTER_VERTICAL);
        lp.leftMargin = dp(24);
        frame.addView(bar, lp);
        // The bar would cover a part of the desktop: a handle at the edge shows and hides it.
        GradientDrawable grip = new GradientDrawable();
        grip.setColor(0x80808080);
        grip.setCornerRadius(dp(2));
        View handle = new View(this);
        handle.setBackground(new InsetDrawable(grip, dp(4), dp(8), dp(12), dp(8)));
        handle.setContentDescription(getString(R.string.bar_handle));
        handle.setOnClickListener(v -> bar.setVisibility(bar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        frame.addView(handle, new FrameLayout.LayoutParams(dp(20), dp(80), Gravity.START | Gravity.CENTER_VERTICAL));
        panel.onTouched(() -> bar.setVisibility(View.GONE));

        KeyRow keys = new KeyRow(this, panel);
        FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(-1, dp(40), Gravity.BOTTOM);
        frame.addView(keys, kp);
        panel.onKeyboard(height -> {
            keys.setVisibility(height > 0 ? View.VISIBLE : View.GONE);
            keys.setTranslationY(-height);
            return height > 0 ? dp(40) : 0;
        });

        getWindow().setDecorFitsSystemWindows(false);
        setContentView(frame);
        hideSystemBars();
        panel.requestFocus();
    }

    private void hideSystemBars() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.hide(WindowInsets.Type.systemBars());
        c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    // ---- What the session tells us (on the link's thread) ----

    @Override
    public void onFrame(Bitmap frame) {
        PanelView p = panel;
        if (p != null) p.show(frame);
    }

    @Override
    public void onCaret(Rect caret, Rect window) {
        main.post(() -> {
            if (panel != null) panel.setCaret(caret, window);
        });
    }

    @Override
    public void onTouchKind(boolean drags, int x, int y) {
        main.post(() -> {
            if (panel != null) panel.setTouchKind(drags, x, y);
        });
    }

    @Override
    public void onPointerShape(int shape) {
        main.post(() -> {
            if (panel != null) panel.setPointerShape(shape);
        });
    }

    void askForMicrophone() {
        if (!isDestroyed() && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, 1);
    }

    // ---- Small view helpers ----

    protected void showLog() {
        StringBuilder sb = new StringBuilder();
        File log = session.kernel.log();
        try (FileInputStream in = new FileInputStream(log)) {
            long skip = Math.max(0, log.length() - 16384);
            in.skip(skip);
            sb.append(Link.readAll(in));
        } catch (IOException e) {
            sb.append(e.getMessage());
        }
        TextView t = text(sb.toString(), 11, 0xFFCFD8DC);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(0xFF0A1530);
        s.addView(t);
        new AlertDialog.Builder(this).setTitle(R.string.log_title).setView(s)
                .setNeutralButton(R.string.help_report, (d, w) -> Report.show(this))
                .setPositiveButton(R.string.close, null).show();
    }

    /** Windows did not start, or ended. `again` is null where there is nothing to try. */
    protected void showLost(int title, String why, Runnable again) {
        if (isDestroyed() || isFinishing()) return;
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(title).setMessage(why).setCancelable(false)
                .setNegativeButton(R.string.close, (d, w) -> finishAndRemoveTask());
        if (again != null) b.setPositiveButton(R.string.lost_again, (d, w) -> again.run());
        AlertDialog d = b.setNeutralButton(R.string.help_report, null).show();
        // The report opens above it, and leads back to it.
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> Report.show(this));
    }

    protected TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    protected View barButton(int label, Runnable r) {
        TextView t = text(getString(label), 13, Color.WHITE);
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(v -> {
            ((View) v.getParent()).setVisibility(View.GONE);
            r.run();
        });
        t.setFocusable(false);
        bar.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    protected int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
