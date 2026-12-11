package com.inchristsudhakar.app;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SavedStore {

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "saved");
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    private static File fileFor(Context c, String url) {
        return new File(dir(c), Integer.toHexString(url.hashCode()) + "_" + url.length() + ".json");
    }

    static boolean isSaved(Context c, String url) {
        return url != null && fileFor(c, url).exists();
    }

    static void save(Context c, MainActivity.Post p) {
        if (p == null || p.url == null) {
            return;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("title", p.title);
            o.put("date", p.date);
            o.put("url", p.url);
            o.put("image", p.image == null ? "" : p.image);
            o.put("html", p.html == null ? "" : p.html);
            FileOutputStream out = new FileOutputStream(fileFor(c, p.url));
            out.write(o.toString().getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {
        }
    }

    static void remove(Context c, String url) {
        if (url != null) {
            fileFor(c, url).delete();
        }
    }

    static List<MainActivity.Post> loadAll(Context c) {
        List<MainActivity.Post> out = new ArrayList<>();
        File[] files = dir(c).listFiles();
        if (files == null) {
            return out;
        }
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File f : files) {
            try {
                FileInputStream in = new FileInputStream(f);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    bo.write(buf, 0, n);
                }
                in.close();
                JSONObject o = new JSONObject(bo.toString("UTF-8"));
                MainActivity.Post p = new MainActivity.Post();
                p.title = o.getString("title");
                p.date = o.getString("date");
                p.url = o.getString("url");
                String img = o.optString("image", "");
                p.image = img.isEmpty() ? null : img;
                p.html = o.optString("html", "");
                out.add(p);
            } catch (Exception ignored) {
            }
        }
        return out;
    }
}
