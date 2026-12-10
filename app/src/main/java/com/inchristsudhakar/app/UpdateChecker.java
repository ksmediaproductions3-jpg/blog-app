package com.inchristsudhakar.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AlertDialog;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class UpdateChecker {

    private static final String API =
            "https://api.github.com/repos/ksmediaproductions3-jpg/blog-app/releases/latest";
    private static final String DOWNLOAD =
            "https://github.com/ksmediaproductions3-jpg/blog-app/releases/latest/download/InChrist.apk";

    public static void check(final Activity activity) {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(10000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                BufferedReader r = new BufferedReader(
                        new InputStreamReader(c.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) {
                    sb.append(line);
                }
                r.close();
                c.disconnect();

                final String tag = new JSONObject(sb.toString()).getString("tag_name");
                String current = activity.getPackageManager()
                        .getPackageInfo(activity.getPackageName(), 0).versionName;
                if (isNewer(tag, current)) {
                    SharedPreferences prefs =
                            activity.getSharedPreferences("update", Context.MODE_PRIVATE);
                    if (tag.equals(prefs.getString("skipped", ""))) {
                        return;
                    }
                    new Handler(Looper.getMainLooper()).post(() -> show(activity, tag));
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    private static boolean isNewer(String latest, String current) {
        int[] a = parse(latest);
        int[] b = parse(current);
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) {
                return a[i] > b[i];
            }
        }
        return false;
    }

    private static int[] parse(String v) {
        int[] out = new int[3];
        String clean = v.replaceAll("[^0-9.]", "");
        String[] parts = clean.split("\\.");
        for (int i = 0; i < 3 && i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    private static void show(final Activity activity, final String tag) {
        if (activity.isFinishing()) {
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle("New version available")
                .setMessage("InChrist " + tag
                        + " is ready. Download it to get the latest improvements.")
                .setPositiveButton("Download", (d, w) -> activity.startActivity(
                        new Intent(Intent.ACTION_VIEW, Uri.parse(DOWNLOAD))))
                .setNegativeButton("Later", (d, w) -> activity
                        .getSharedPreferences("update", Context.MODE_PRIVATE)
                        .edit().putString("skipped", tag).apply())
                .show();
    }
}
