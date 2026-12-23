package com.inchristsudhakar.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class NewPostService extends JobService {

    static final int JOB_ID = 4201;
    private static final int NEW_POST_ID = 1001;
    private static final int DAY_REMINDER_ID = 1002;
    private static final String CHANNEL_POSTS = "new_posts";
    private static final String CHANNEL_DAYS = "post_days";
    private static final String PREFS = "notify";
    private static final String KEY_LAST = "lastUrl";
    private static final String KEY_REMINDER = "reminderDay";
    private static final String FEED =
            "https://inchristsudhakar.blogspot.com/feeds/posts/default?alt=json&max-results=10";

    static void schedule(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) {
                return;
            }
            for (JobInfo j : js.getAllPendingJobs()) {
                if (j.getId() == JOB_ID) {
                    return;
                }
            }
            JobInfo info = new JobInfo.Builder(JOB_ID, new ComponentName(c, NewPostService.class))
                    .setPeriodic(60L * 60L * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build();
            js.schedule(info);
        } catch (Exception ignored) {
        }
    }

    static void markSeen(Context c, String url) {
        if (url == null) {
            return;
        }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_LAST, url).apply();
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(() -> {
            try {
                remindIfPublishingDay();
            } catch (Exception ignored) {
            }
            try {
                check();
            } catch (Exception ignored) {
            }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    private void remindIfPublishingDay() {
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("alerts_days", true)) {
            return;
        }
        Calendar c = Calendar.getInstance();
        int day = c.get(Calendar.DAY_OF_WEEK);
        int hour = c.get(Calendar.HOUR_OF_DAY);
        if (day != Calendar.MONDAY && day != Calendar.FRIDAY) {
            return;
        }
        if (hour < 8 || hour >= 21) {
            return;
        }
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
        if (today.equals(prefs.getString(KEY_REMINDER, ""))) {
            return;
        }
        prefs.edit().putString(KEY_REMINDER, today).apply();
        show(DAY_REMINDER_ID, CHANNEL_DAYS, "Posting days",
                "New post today",
                "One new post will be released today on InChrist. Open the app to read it.",
                new Intent(this, MainActivity.class));
    }

    private void check() throws Exception {
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String last = prefs.getString(KEY_LAST, null);

        HttpURLConnection c = (HttpURLConnection) new URL(FEED).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) {
            sb.append(line);
        }
        r.close();
        c.disconnect();

        JSONObject feed = new JSONObject(sb.toString()).getJSONObject("feed");
        if (!feed.has("entry")) {
            return;
        }
        JSONArray entries = feed.getJSONArray("entry");
        List<String> titles = new ArrayList<>();
        List<String> urls = new ArrayList<>();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.getJSONObject(i);
            String title = e.getJSONObject("title").getString("$t");
            String link = null;
            JSONArray links = e.getJSONArray("link");
            for (int j = 0; j < links.length(); j++) {
                JSONObject l = links.getJSONObject(j);
                if ("alternate".equals(l.getString("rel"))) {
                    link = l.getString("href");
                }
            }
            if (link != null) {
                titles.add(title);
                urls.add(link);
            }
        }
        if (urls.isEmpty()) {
            return;
        }
        if (last == null) {
            prefs.edit().putString(KEY_LAST, urls.get(0)).apply();
            return;
        }
        int idx = urls.indexOf(last);
        int count = idx < 0 ? urls.size() : idx;
        if (count <= 0) {
            return;
        }
        prefs.edit().putString(KEY_LAST, urls.get(0)).apply();
        if (!prefs.getBoolean("alerts_posts", true)) {
            return;
        }
        notifyNew(count, titles.get(0), urls.get(0));
    }

    private void notifyNew(int count, String latestTitle, String latestUrl) {
        Intent open;
        String title;
        String text;
        if (count == 1) {
            open = new Intent(this, PostActivity.class);
            open.putExtra("url", latestUrl);
            open.putExtra("title", latestTitle);
            title = "New post on InChrist";
            text = latestTitle;
        } else {
            open = new Intent(this, MainActivity.class);
            title = count + " new posts on InChrist";
            text = "Latest: " + latestTitle;
        }
        show(NEW_POST_ID, CHANNEL_POSTS, "New posts", title, text, open);
    }

    private void show(int id, String channel, String channelName,
                      String title, String text, Intent open) {
        NotificationManager nm =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || !nm.areNotificationsEnabled()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    channel, channelName, NotificationManager.IMPORTANCE_DEFAULT);
            nm.createNotificationChannel(ch);
        }
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder b = new NotificationCompat.Builder(this, channel)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setColor(0xFFE3B341)
                .setAutoCancel(true)
                .setContentIntent(pi);
        nm.notify(id, b.build());
    }
}
