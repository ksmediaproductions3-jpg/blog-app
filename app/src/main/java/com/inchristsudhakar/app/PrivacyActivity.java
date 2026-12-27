package com.inchristsudhakar.app;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class PrivacyActivity extends AppCompatActivity {

    private static final String[][] SECTIONS = {
            {"Who we are",
                    "InChrist is a free app made by Sudhakar to read the blog "
                            + "inchristsudhakar.blogspot.com. You can write to "
                            + "sudhakarkotha65@gmail.com with any question."},
            {"What we collect",
                    "Nothing. The app has no sign-up, no account, no ads, and no analytics or "
                            + "tracking tools. We do not collect your name, phone number, "
                            + "location or contacts."},
            {"What stays on your phone",
                    "Your saved posts, your reading choices (text size, light or dark mode), "
                            + "your notification choices, and a copy of recent posts so the app "
                            + "can open without internet. This stays on your phone. You can remove "
                            + "it by clearing the app's storage or by uninstalling the app."},
            {"Internet use",
                    "The app loads posts and pages from the blog (Blogger, a Google service), "
                            + "and verses, books and announcements from GitHub. Like any website, "
                            + "these services can see your internet address when the app connects. "
                            + "Their own policies explain how they handle that."},
            {"Notifications",
                    "If you allow them, the app checks the blog about once an hour for new posts "
                            + "and shows an alert. On Mondays and Fridays it also shows a reminder. "
                            + "You can turn these off in Settings or in your phone's settings."},
            {"Links to other apps",
                    "Some buttons open your email app, Instagram or your web browser. "
                            + "Those apps have their own privacy policies."},
            {"Changes",
                    "If this policy changes, the new version will appear on this screen."}
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy);
        setTitle("Privacy policy");
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        LinearLayout box = findViewById(R.id.privacyBox);
        add(box, "Last updated: 26 December 2026", 13, R.color.c_text2, false, 0);
        for (String[] s : SECTIONS) {
            add(box, s[0], 17, R.color.c_gold, true, 22);
            add(box, s[1], 15, R.color.c_text, false, 6);
        }
    }

    private void add(LinearLayout box, String text, int sp, int colorRes,
                     boolean bold, int topDp) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(getColor(colorRes));
        t.setLineSpacing(0f, 1.2f);
        if (bold) {
            t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (topDp * getResources().getDisplayMetrics().density);
        t.setLayoutParams(lp);
        box.addView(t);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
