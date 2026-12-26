package com.pocketnt.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.util.Log;
import android.widget.Toast;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether there is a newer PocketNT. At most once a day the app asks GitHub for the address of the latest release, which
 * ends in its version; it sends nothing but that request, and the user gets the new one from there. It can be turned off.
 */
final class Updates {
    static final String PAGE = "https://github.com/Alihkhawaher/PocketNT/releases/latest";
    private static final Pattern TAG = Pattern.compile("/releases/tag/v(\\d+(?:\\.\\d+)*)$");
    private static final long DAY = 24 * 3600 * 1000L;

    /** For development: these are the versions, not those of the app and on the web. */
    static String pretendCurrent, pretendLatest;

    private Updates() { }

    static String version(Context ctx) {
        if (pretendCurrent != null) return pretendCurrent;
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("app", Context.MODE_PRIVATE);
    }

    private static boolean on(Context ctx) {
        return prefs(ctx).getBoolean("look for updates", true);
    }

    /** Once a day, and only heard of if there is one. */
    static void look(Activity a) {
        long now = System.currentTimeMillis(), last = prefs(a).getLong("looked for updates", 0);
        if (!on(a) || now >= last && now - last < DAY) return;
        ask(a, latest -> {
            if (latest == null) return;  // another time
            prefs(a).edit().putLong("looked for updates", now).apply();
            if (newer(latest, version(a)) && !latest.equals(prefs(a).getString("skipped update", null))) offer(a, latest, true);
        });
    }

    /** The user wants to know. */
    static void lookNow(Activity a) {
        Toast.makeText(a, R.string.update_looking, Toast.LENGTH_SHORT).show();
        ask(a, latest -> {
            if (latest != null && newer(latest, version(a))) {
                offer(a, latest, false);
                return;
            }
            boolean on = on(a);
            new AlertDialog.Builder(a).setTitle(latest == null ? R.string.update_unknown : R.string.update_none)
                    .setMessage(a.getString(R.string.update_yours, version(a)) + "\n"
                            + a.getString(on ? R.string.update_is_on : R.string.update_is_off))
                    .setNeutralButton(on ? R.string.update_turn_off : R.string.update_turn_on, (d, w) -> turn(a, !on))
                    .setPositiveButton(R.string.close, null).show();
        });
    }

    private static void turn(Activity a, boolean on) {
        prefs(a).edit().putBoolean("look for updates", on).apply();
        Toast.makeText(a, on ? R.string.update_is_on : R.string.update_is_off, Toast.LENGTH_LONG).show();
    }

    private static void offer(Activity a, String latest, boolean byItself) {
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(a.getString(R.string.update_title, latest))
                .setMessage(a.getString(R.string.update_about, version(a)))
                .setPositiveButton(R.string.update_get, (d, w) -> Help.open(a, PAGE))
                .setNegativeButton(R.string.later, null);
        if (byItself) b.setNeutralButton(R.string.update_skip, (d, w) -> prefs(a).edit().putString("skipped update", latest).apply());
        b.show();
    }

    /** The answer comes on the main thread, null if there is none, and only while the activity is there. */
    private static void ask(Activity a, Consumer<String> then) {
        new Thread(() -> {
            String latest = pretendLatest != null ? pretendLatest : latest();
            a.runOnUiThread(() -> {
                if (!a.isDestroyed() && !a.isFinishing()) then.accept(latest);
            });
        }, "pocketnt-updates").start();
    }

    private static String latest() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(PAGE).openConnection();
            c.setInstanceFollowRedirects(false);  // where it leads is the answer
            c.setRequestMethod("HEAD");
            c.setRequestProperty("User-Agent", "PocketNT");
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.getResponseCode();
            Matcher m = TAG.matcher(String.valueOf(c.getHeaderField("Location")));
            return m.find() ? m.group(1) : null;
        } catch (IOException e) {
            Log.i(Kernel.TAG, "updates: " + e);
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = Integer.compare(number(x, i), number(y, i));
            if (d != 0) return d > 0;
        }
        return false;
    }

    private static int number(String[] parts, int i) {
        try {
            return i < parts.length ? Integer.parseInt(parts[i]) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
