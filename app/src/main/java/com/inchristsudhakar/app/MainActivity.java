package com.inchristsudhakar.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String FEED =
            "https://inchristsudhakar.blogspot.com/feeds/posts/default?alt=json&max-results=500";

    static class Post {
        String title;
        String date;
        String url;
    }

    private final List<Post> all = new ArrayList<>();
    private final List<Post> shown = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private PostAdapter adapter;
    private SwipeRefreshLayout refresh;
    private EditText searchBox;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        refresh = findViewById(R.id.refresh);
        searchBox = findViewById(R.id.searchBox);
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PostAdapter();
        list.setAdapter(adapter);

        refresh.setOnRefreshListener(this::load);

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                filter();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        refresh.setRefreshing(true);
        load();
    }

    private void load() {
        executor.execute(() -> {
            try {
                URL url = new URL(FEED);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(15000);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                reader.close();
                conn.disconnect();

                JSONObject feed = new JSONObject(sb.toString()).getJSONObject("feed");
                final List<Post> result = new ArrayList<>();
                if (feed.has("entry")) {
                    JSONArray entries = feed.getJSONArray("entry");
                    for (int i = 0; i < entries.length(); i++) {
                        JSONObject e = entries.getJSONObject(i);
                        Post p = new Post();
                        p.title = e.getJSONObject("title").getString("$t");
                        p.date = e.getJSONObject("published").getString("$t").substring(0, 10);
                        JSONArray links = e.getJSONArray("link");
                        for (int j = 0; j < links.length(); j++) {
                            JSONObject l = links.getJSONObject(j);
                            if ("alternate".equals(l.getString("rel"))) {
                                p.url = l.getString("href");
                            }
                        }
                        if (p.url != null) {
                            result.add(p);
                        }
                    }
                }
                handler.post(() -> {
                    all.clear();
                    all.addAll(result);
                    filter();
                    refresh.setRefreshing(false);
                });
            } catch (Exception ex) {
                handler.post(() -> {
                    refresh.setRefreshing(false);
                    Toast.makeText(MainActivity.this,
                            "Could not load posts. Check your internet and pull down to retry.",
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void filter() {
        String q = searchBox.getText().toString().trim().toLowerCase();
        shown.clear();
        for (Post p : all) {
            if (q.isEmpty() || p.title.toLowerCase().contains(q)) {
                shown.add(p);
            }
        }
        adapter.notifyDataSetChanged();
    }

    class PostAdapter extends RecyclerView.Adapter<PostAdapter.VH> {

        class VH extends RecyclerView.ViewHolder {
            TextView title;
            TextView date;

            VH(View v) {
                super(v);
                title = v.findViewById(R.id.title);
                date = v.findViewById(R.id.date);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_post, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            final Post p = shown.get(position);
            holder.title.setText(p.title);
            holder.date.setText(p.date);
            holder.itemView.setOnClickListener(v -> {
                Intent i = new Intent(MainActivity.this, PostActivity.class);
                i.putExtra("url", p.url);
                i.putExtra("title", p.title);
                startActivity(i);
            });
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }
    }
}
