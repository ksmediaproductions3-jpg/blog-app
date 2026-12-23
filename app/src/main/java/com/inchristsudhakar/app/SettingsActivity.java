package com.inchristsudhakar.app;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

public class SettingsActivity extends AppCompatActivity {

    private static final String EMAIL = "sudhakarkotha65@gmail.com";
    private static final String SHARE_LINK =
            "https://github.com/ksmediaproductions3-jpg/blog-app/releases/latest";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        setTitle("Settings");
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        final SharedPreferences notify = getSharedPreferences("notify", Context.MODE_PRIVATE);
        final SharedPreferences reader = getSharedPreferences("reader", Context.MODE_PRIVATE);

        SwitchCompat swPosts = findViewById(R.id.swPosts);
        swPosts.setChecked(notify.getBoolean("alerts_posts", true));
        swPosts.setOnCheckedChangeListener((b, on) ->
                notify.edit().putBoolean("alerts_posts", on).apply());

        SwitchCompat swDays = findViewById(R.id.swDays);
        swDays.setChecked(notify.getBoolean("alerts_days", true));
        swDays.setOnCheckedChangeListener((b, on) ->
                notify.edit().putBoolean("alerts_days", on).apply());

        SwitchCompat swDark = findViewById(R.id.swDark);
        swDark.setChecked(reader.getBoolean("dark", true));
        swDark.setOnCheckedChangeListener((b, on) ->
                reader.edit().putBoolean("dark", on).apply());

        findViewById(R.id.btnPhoneSettings).setOnClickListener(v -> openPhoneSettings());

        findViewById(R.id.btnShareApp).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT,
                    "Read the InChrist app, free for Android:\n" + SHARE_LINK);
            startActivity(Intent.createChooser(i, "Share"));
        });

        String version = "";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        final String ver = version;
        ((TextView) findViewById(R.id.versionText)).setText("InChrist version " + ver);

        findViewById(R.id.btnFeedback).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + EMAIL
                    + "?subject=" + Uri.encode("InChrist app feedback (v" + ver + ")")));
            try {
                startActivity(i);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, "No email app found", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openPhoneSettings() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 26) {
            i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        } else {
            i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + getPackageName()));
        }
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Could not open settings", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
