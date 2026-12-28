package com.inchristsudhakar.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;

public class VerseWidget extends AppWidgetProvider {

    private static final String VERSES_URL =
            "https://raw.githubusercontent.com/ksmediaproductions3-jpg/blog-app/main/verses.json";
    private static final String DEFAULT_TEXT = "Herein is our love made perfect, that we may "
            + "have boldness in the day of judgment: because as he is, so are we in this world.";
    private static final String DEFAULT_REF = "1 John 4:17";

    @Override
    public void onUpdate(final Context context, final AppWidgetManager manager,
                         final int[] ids) {
        final BroadcastReceiver.PendingResult pending = goAsync();
        new Thread(() -> {
            try {
                String text = DEFAULT_TEXT;
                String ref = DEFAULT_REF;

                File cache = new File(context.getFilesDir(), "verses.json");
                String json = null;
                try {
                    json = fetch();
                    FileOutputStream out = new FileOutputStream(cache);
                    out.write(json.getBytes("UTF-8"));
                    out.close();
                } catch (Exception e) {
                    json = readCache(cache);
                }

                if (json != null) {
                    try {
                        JSONArray arr = new JSONObject(json).getJSONArray("verses");
                        if (arr.length() > 0) {
                            Calendar cal = Calendar.getInstance();
                            int idx = (cal.get(Calendar.YEAR) * 366
                                    + cal.get(Calendar.DAY_OF_YEAR)) % arr.length();
                            JSONObject o = arr.getJSONObject(idx);
                            text = o.getString("text");
                            ref = o.getString("ref");
                        }
                    } catch (Exception ignored) {
                    }
                }

                for (int id : ids) {
                    RemoteViews views = new RemoteViews(
                            context.getPackageName(), R.layout.widget_verse);
                    views.setTextViewText(R.id.widgetVerse, "\u201C" + text + "\u201D");
                    views.setTextViewText(R.id.widgetRef, ref);
                    PendingIntent pi = PendingIntent.getActivity(context, 0,
                            new Intent(context, MainActivity.class),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    views.setOnClickPendingIntent(R.id.widgetRoot, pi);
                    manager.updateAppWidget(id, views);
                }
            } finally {
                pending.finish();
            }
        }).start();
    }

    private static String fetch() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(VERSES_URL).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(6000);
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) {
            sb.append(line).append('\n');
        }
        r.close();
        c.disconnect();
        return sb.toString();
    }

    private static String readCache(File f) {
        try {
            if (!f.exists()) {
                return null;
            }
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                bo.write(buf, 0, n);
            }
            in.close();
            return bo.toString("UTF-8");
        } catch (Exception e) {
            return null;
        }
    }
}
