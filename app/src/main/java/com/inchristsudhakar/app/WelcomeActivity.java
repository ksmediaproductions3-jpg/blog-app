package com.inchristsudhakar.app;

import android.content.Context;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class WelcomeActivity extends AppCompatActivity {

    private final String[] icons = {"\uD83D\uDCD6", "\uD83D\uDD16", "\uD83D\uDD14"};
    private final String[] titles = {
            "Read the Word",
            "Save for later",
            "Never miss a post"
    };
    private final String[] texts = {
            "New posts, topics and favourites are all in one place. "
                    + "Pull down on the home screen any time to refresh.",
            "Tap Save inside any post to keep it in your Library. "
                    + "Saved posts can be read even without internet.",
            "Allow notifications to hear about new posts. "
                    + "A reminder also comes every Monday and Friday."
    };

    private int page = 0;
    private TextView icon;
    private TextView title;
    private TextView text;
    private TextView dots;
    private TextView next;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        setContentView(R.layout.activity_welcome);

        icon = findViewById(R.id.welcomeIcon);
        title = findViewById(R.id.welcomeTitle);
        text = findViewById(R.id.welcomeText);
        dots = findViewById(R.id.welcomeDots);
        next = findViewById(R.id.welcomeNext);

        findViewById(R.id.welcomeSkip).setOnClickListener(v -> finishTour());
        next.setOnClickListener(v -> {
            if (page < icons.length - 1) {
                page++;
                show();
            } else {
                finishTour();
            }
        });
        show();
    }

    private void show() {
        icon.setText(icons[page]);
        title.setText(titles[page]);
        text.setText(texts[page]);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < icons.length; i++) {
            sb.append(i == page ? "\u25CF" : "\u25CB");
            if (i < icons.length - 1) {
                sb.append("  ");
            }
        }
        dots.setText(sb.toString());
        next.setText(page == icons.length - 1 ? "Get started" : "Next");
    }

    private void finishTour() {
        getSharedPreferences("app", Context.MODE_PRIVATE)
                .edit().putBoolean("tour_done", true).apply();
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        finishTour();
    }
}
