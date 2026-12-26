package com.pocketnt.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;

/**
 * What somebody else needs to know to find a mistake on this phone: the phone, its GPU, how Windows started and ended, and
 * the log. The user sees all of it before it goes anywhere, and is the one who sends it. Names of the user's files and
 * web addresses are taken out.
 */
final class Report {
    private static final int HEAD = 8000, TAIL = 24000;  // of the log; GitHub takes 65536 characters

    private Report() { }

    static void show(Activity a) {
        Gpu.ask(a, () -> {
            if (!a.isDestroyed()) show(a, text(a));
        });
    }

    private static void show(Activity a, String report) {
        TextView t = new TextView(a);
        t.setText(report);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextColor(0xFFCFD8DC);
        t.setTextIsSelectable(true);
        int pad = Math.round(16 * a.getResources().getDisplayMetrics().density);
        t.setPadding(pad, pad / 2, pad, pad / 2);
        ScrollView s = new ScrollView(a);
        s.setBackgroundColor(0xFF0A1530);
        s.addView(t);
        new AlertDialog.Builder(a).setTitle(R.string.report_title).setView(s)
                .setPositiveButton(R.string.report_share, (d, w) -> a.startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "PocketNT")
                                .putExtra(Intent.EXTRA_TEXT, report), null)))
                .setNegativeButton(R.string.close, null).show();
    }

    private static String phone() {
        return Build.MODEL.toLowerCase(Locale.ROOT).startsWith(Build.MANUFACTURER.toLowerCase(Locale.ROOT))
                ? Build.MODEL : Build.MANUFACTURER + " " + Build.MODEL;
    }

    private static String chip() {
        return Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL;
    }

    private static String text(Activity a) {
        Session session = Session.get(a);
        Kernel kernel = session.kernel;
        ActivityManager am = a.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(memory);
        SharedPreferences prefs = a.getSharedPreferences("app", Context.MODE_PRIVATE);  // no version: PocketNT 0.1.2 or older installed it
        DisplayMetrics m = a.getResources().getDisplayMetrics();
        StringBuilder b = new StringBuilder();
        line(b, "PocketNT", Updates.version(a) + ", in " + a.getResources().getConfiguration().getLocales().get(0).toLanguageTag());
        line(b, "Phone", phone() + ", " + chip());
        line(b, "Android", Build.VERSION.RELEASE + " (" + Build.VERSION.SDK_INT + "), patch " + Build.VERSION.SECURITY_PATCH + ", " + Build.DISPLAY);
        line(b, "Linux", System.getProperty("os.version") + ", pages of " + Kernel.pageSize());
        line(b, "Memory", gb(memory.availMem) + " free of " + gb(memory.totalMem) + (memory.lowMemory ? ", low" : ""));
        line(b, "Storage", gb(a.getFilesDir().getUsableSpace()) + " free");
        line(b, "Screen", m.widthPixels + " x " + m.heightPixels + ", " + m.densityDpi + " dpi");
        line(b, "Windows", !kernel.installed() ? "not installed" : prefs.getString("windows version", "24H2") + ", "
                + prefs.getString("windows language", "?")
                + (kernel.hasDriveD() ? ", with drive D:" : ""));
        line(b, "Session", kernel.story());
        b.append("\nGraphics\n").append(Gpu.text()).append('\n');
        String ends = ends(a, am);
        if (!ends.isEmpty()) b.append("\nThe app ended before\n").append(ends);
        String log = log(kernel.log());
        if (!log.isEmpty()) b.append("\nLog\n").append(log);
        return clean(b.toString().trim());
    }

    private static void line(StringBuilder b, String name, String what) {
        b.append(String.format("%-9s", name)).append(what).append('\n');
    }

    private static String gb(long bytes) {
        return String.format(Locale.ROOT, "%.1f GB", bytes / 1e9);
    }

    /** How the app's own processes ended, but for those the user closed. */
    private static String ends(Context ctx, ActivityManager am) {
        StringBuilder b = new StringBuilder();
        for (ApplicationExitInfo e : am.getHistoricalProcessExitReasons(ctx.getPackageName(), 0, 8)) {
            switch (e.getReason()) {
                case ApplicationExitInfo.REASON_USER_REQUESTED: case ApplicationExitInfo.REASON_USER_STOPPED:
                case ApplicationExitInfo.REASON_EXIT_SELF: case ApplicationExitInfo.REASON_PERMISSION_CHANGE:
                    continue;
                default:
            }
            b.append(new java.util.Date(e.getTimestamp()).toInstant()).append(" reason ").append(e.getReason())
                    .append(", status ").append(e.getStatus()).append(", ").append(e.getDescription()).append('\n');
        }
        try {
            b.append(new String(Files.readAllBytes(crashFile(ctx).toPath()), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // it never crashed
        }
        return b.toString();
    }

    private static String log(File f) {
        try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
            long size = in.length();
            if (size <= HEAD + TAIL) return part(in, 0, (int) size);
            return part(in, 0, HEAD) + "\n... " + (size - HEAD - TAIL) + " bytes left out ...\n" + part(in, size - TAIL, TAIL);
        } catch (IOException e) {
            return "";
        }
    }

    private static String part(RandomAccessFile in, long at, int n) throws IOException {
        byte[] b = new byte[n];
        in.seek(at);
        in.readFully(b);
        return new String(b, StandardCharsets.UTF_8);
    }

    /** Without the names of the user's files, web addresses and mail addresses. */
    static String clean(String s) {
        String rest = "[^\"'<>|\\r\\n]*";
        return s.replaceAll("(?i)(https?|ftp)://[^\\s\"'<>]*", "$1://...")
                .replaceAll("[\\w.+-]+@[\\w-]+\\.[\\w.-]+", "...@...")
                .replaceAll("(?i)(Users[\\\\/]+user[\\\\/]+(?:Desktop|Documents|Downloads|Pictures|Music|Videos))[\\\\/]" + rest, "$1/...")
                .replaceAll("(?i)\\bD:[\\\\/]" + rest, "D:/...")
                .replaceAll("(/storage/emulated/\\d+|/sdcard)/" + rest, "$1/...");
    }

    // ---- The app's own mistakes ----

    private static File crashFile(Context ctx) {
        return new File(ctx.getFilesDir(), "crash.txt");
    }

    /** Keeps what the app stumbled over for the next report. */
    static void keepCrashes(Context ctx) {
        File to = crashFile(ctx);
        Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
        String version = Updates.version(ctx);
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            StringWriter w = new StringWriter();
            e.printStackTrace(new PrintWriter(w));
            String s = version + ", " + thread.getName() + ": " + w;
            try {
                Files.write(to.toPath(), s.substring(0, Math.min(s.length(), 6000)).getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignored) {
                // then not
            }
            if (before != null) before.uncaughtException(thread, e);
        });
    }
}
