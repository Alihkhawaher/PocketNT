package com.pocketnt.app;

import android.app.AlertDialog;
import android.app.ProgressDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

/**
 * Programs that are known to work, installed with one tap. Each comes from its maker's own site; res/raw/get.cmd then
 * installs it inside Windows, in a window the user sees.
 */
final class Programs {
    private static final class Program {
        final String id, name, address, file, exe, sha256;
        final int what;
        final int mb, needs;  // the download, and the space installing takes

        Program(String id, String name, int what, String file, String exe, int mb, int needs, String sha256, String address) {
            this.id = id;
            this.name = name;
            this.what = what;
            this.file = file;
            this.exe = exe;
            this.mb = mb;
            this.needs = needs;
            this.sha256 = sha256;
            this.address = address;
        }
    }

    private static final Program SEVEN_ZIP = new Program("7zip", "7-Zip", R.string.program_archives, "7zip.exe", "7-Zip/7z.exe",
            2, 10, "036a00d478ef81f4b4b85fb37b0f934d558341f3f51aa7d36d2a26454740e625", "https://www.7-zip.org/a/7z2606-arm64.exe");

    private static final Program[] ALL = {
        new Program("chrome", "Google Chrome", R.string.program_browser, "chrome.msi", "Google/Chrome/Application/chrome.exe",
                171, 1500, null, "https://dl.google.com/dl/chrome/install/googlechromestandaloneenterprise_arm64.msi"),  // the newest: always another one
        new Program("vlc", "VLC", R.string.program_video, "vlc.7z", "VideoLAN/VLC/vlc.exe",
                34, 350, "4c448ca4995bafc4954a4c929bc7dad756eb0a234afc9d58946ad05b8fe51389", "https://get.videolan.org/vlc/3.0.24/winarm64/vlc-3.0.24-winarm64.7z"),
        new Program("notepadpp", "Notepad++", R.string.program_text, "notepadpp.zip", "Notepad++/notepad++.exe",
                8, 60, "de0c5d1f15ccbdeac05421e1c282cb3d7e2da97bac674efa576d8ace04a5f20b", "https://github.com/notepad-plus-plus/notepad-plus-plus/releases/download/v8.9.9.1/npp.8.9.9.1.portable.arm64.zip"),
        SEVEN_ZIP,
    };

    private final MainActivity a;
    private final File root, folder;
    private volatile boolean cancelled;

    private Programs(MainActivity a, File root) {
        this.a = a;
        this.root = root;
        folder = new File(root, "ProgramData/PocketNT");
    }

    static void show(MainActivity a, File root) {
        new Programs(a, root).show();
    }

    private boolean has(Program p) {
        return new File(root, "Program Files/" + p.exe).isFile();
    }

    private void show() {
        CharSequence[] names = new CharSequence[ALL.length];
        for (int i = 0; i < ALL.length; i++)
            names[i] = MainActivity.twoLines(a.getString(ALL[i].what),
                    ALL[i].name + " \u00b7 " + (has(ALL[i]) ? a.getString(R.string.program_there) : a.getString(R.string.program_size, ALL[i].mb)));
        new AlertDialog.Builder(a).setTitle(R.string.bar_programs).setItems(names, (d, i) -> ask(ALL[i]))
                .setNegativeButton(R.string.close, null).show();
    }

    private void ask(Program p) {
        String from = p.address.split("/")[2];
        new AlertDialog.Builder(a).setTitle(p.name).setMessage(a.getString(R.string.program_about, from, p.mb, p.needs))
                .setPositiveButton(has(p) ? R.string.program_again : R.string.program_get, (d, w) -> get(p))
                .setNegativeButton(R.string.cancel, null).show();
    }

    @SuppressWarnings("deprecation")
    private void get(Program p) {
        if (root.getUsableSpace() < (p.needs + p.mb) * 1_000_000L) {
            fail(p, a.getString(R.string.program_space, p.needs + p.mb));
            return;
        }
        ProgressDialog shown = new ProgressDialog(a);
        shown.setTitle(p.name);
        shown.setMessage(a.getString(R.string.program_loading));
        shown.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        shown.setMax(p.mb);
        shown.setProgressNumberFormat("%1d / %2d MB");
        shown.setCancelable(false);
        shown.setButton(AlertDialog.BUTTON_NEGATIVE, a.getString(R.string.cancel), (d, w) -> cancelled = true);
        shown.show();
        new Thread(() -> {
            String wrong = null;
            List<Program> todo = new ArrayList<>();
            if (p != SEVEN_ZIP && !has(SEVEN_ZIP)) todo.add(SEVEN_ZIP);  // unpacks the others
            todo.add(p);
            try {
                folder.mkdirs();
                try (InputStream in = a.getResources().openRawResource(R.raw.get)) {
                    Files.copy(in, new File(folder, "get.cmd").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                for (Program one : todo) load(one, one == p ? shown : null);
            } catch (IOException e) {
                wrong = String.valueOf(e.getMessage());
            }
            String why = wrong;
            a.runOnUiThread(() -> {
                if (a.isDestroyed()) return;
                shown.dismiss();
                if (cancelled) return;
                if (why != null) {
                    fail(p, why);
                    return;
                }
                StringBuilder run = new StringBuilder("C:\\Windows\\System32\\cmd.exe\t/c\t");
                for (Program one : todo) run.append(one == todo.get(0) ? "" : " & ").append("C:\\ProgramData\\PocketNT\\get.cmd ").append(one.id);
                a.launch(run.toString());
            });
        }, "pocketnt-program").start();
    }

    private void fail(Program p, String why) {
        new AlertDialog.Builder(a).setTitle(a.getString(R.string.program_failed, p.name)).setMessage(why)
                .setPositiveButton(R.string.close, null).show();
    }

    private void load(Program p, @SuppressWarnings("deprecation") ProgressDialog shown) throws IOException {
        File to = new File(folder, p.file), part = new File(folder, p.file + ".part");
        HttpURLConnection c = (HttpURLConnection) new URL(p.address).openConnection();
        try {
            c.setRequestProperty("User-Agent", "PocketNT");
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            if (c.getResponseCode() != 200) throw new IOException(p.address.split("/")[2] + ": " + c.getResponseCode());
            long all = c.getContentLengthLong(), done = 0;
            MessageDigest sum = MessageDigest.getInstance("SHA-256");
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] b = new byte[1 << 16];
                for (int n; (n = in.read(b)) > 0; ) {
                    if (cancelled) throw new IOException("cancelled");
                    out.write(b, 0, n);
                    sum.update(b, 0, n);
                    done += n;
                    if (shown == null) continue;
                    if (all > 0) shown.setMax((int) (all >> 20));
                    shown.setProgress((int) (done >> 20));
                }
            }
            if (all > 0 && done != all) throw new IOException(a.getString(R.string.program_broken));
            StringBuilder hex = new StringBuilder();
            for (byte x : sum.digest()) hex.append(String.format("%02x", x));
            if (p.sha256 != null && !p.sha256.contentEquals(hex)) throw new IOException(a.getString(R.string.program_broken));
            if (!part.renameTo(to)) throw new IOException("rename " + part);
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        } finally {
            part.delete();
            c.disconnect();
        }
    }
}
