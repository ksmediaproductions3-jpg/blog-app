package com.inchristsudhakar.app;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {

    private static final String BLOG = "https://inchristsudhakar.blogspot.com";
    private static final String FEED = BLOG + "/feeds/posts/default?alt=json&max-results=500";
    private static final String ABOUT_URL = BLOG + "/p/about.html";
    private static final String CONTACT_URL = BLOG + "/p/contact.html";
    private static final String EMAIL = "sudhakarkotha65@gmail.com";
    private static final String INSTAGRAM = "https://instagram.com/inchristsudhakar";
    private static final String FAV_LABEL = "favourite";

    private static final Pattern IMG = Pattern.compile(
            "<img[^>]+src\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    private static final int T_STORY = 0;
    private static final int T_FAV_TITLE = 1;
    private static final int T_FAV_ROW = 2;
    private static final int T_CHIPS = 3;
    private static final int T_SECTION = 4;
    private static final int T_POST = 5;

    static class Post {
        String title;
        String date;
        String url;
        String image;
        String html;
        boolean favourite = false;
        List<String> labels = new ArrayList<>();
    }

    private final List<Post> all = new ArrayList<>();
    private final List<Post> shown = new ArrayList<>();
    private final List<Post> favourites = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private final List<Integer> rows = new ArrayList<>();
    private int headerCount = 0;
    private int imageHeight = 0;
    private String selectedLabel = null;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ExecutorService imageExecutor = Executors.newFixedThreadPool(4);
    private final LruCache<String, Bitmap> cache =
            new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 1024 / 6)) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount() / 1024;
                }
            };
    private final Handler handler = new Handler(Looper.getMainLooper());

    private HomeAdapter adapter;
    private SwipeRefreshLayout refresh;
    private EditText searchBox;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        setContentView(R.layout.activity_main);

        imageHeight = (getResources().getDisplayMetrics().widthPixels - dp(40)) * 9 / 16;

        refresh = findViewById(R.id.refresh);
        searchBox = findViewById(R.id.searchBox);
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HomeAdapter();
        list.setAdapter(adapter);

        refresh.setOnRefreshListener(this::load);

        findViewById(R.id.btnSearch).setOnClickListener(v -> toggleSearch());
        findViewById(R.id.btnProfile).setOnClickListener(v -> showSheet());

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

        filter();
        refresh.setRefreshing(true);
        load();
        UpdateChecker.check(this);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void toggleSearch() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (searchBox.getVisibility() == View.VISIBLE) {
            searchBox.setText("");
            searchBox.setVisibility(View.GONE);
            imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        } else {
            searchBox.setVisibility(View.VISIBLE);
            searchBox.requestFocus();
            imm.showSoftInput(searchBox, 0);
        }
    }

    private void openPage(String url, String title) {
        Intent i = new Intent(this, PostActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", title);
        startActivity(i);
    }

    private void openOutside(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app found to open this", Toast.LENGTH_SHORT).show();
        }
    }

    private void showSheet() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View v = getLayoutInflater().inflate(R.layout.sheet_actions, null);
        d.setContentView(v);

        v.findViewById(R.id.closeBtn).setOnClickListener(x -> d.dismiss());
        v.findViewById(R.id.rowMail).setOnClickListener(x -> {
            d.dismiss();
            Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + EMAIL));
            openOutside(i);
        });
        v.findViewById(R.id.rowInstagram).setOnClickListener(x -> {
            d.dismiss();
            openOutside(new Intent(Intent.ACTION_VIEW, Uri.parse(INSTAGRAM)));
        });
        v.findViewById(R.id.rowContact).setOnClickListener(x -> {
            d.dismiss();
            openPage(CONTACT_URL, "Contact");
        });
        v.findViewById(R.id.rowAbout).setOnClickListener(x -> {
            d.dismiss();
            openPage(ABOUT_URL, "About");
        });
        v.findViewById(R.id.rowBooks).setOnClickListener(x -> {
            d.dismiss();
            Toast.makeText(this, "Books are coming soon", Toast.LENGTH_SHORT).show();
        });

        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        d.show();
    }

    private static String bigger(String u) {
        if (u == null) {
            return null;
        }
        u = u.replace("&amp;", "&").replace("http://", "https://");
        if (!u.contains("googleusercontent.com") && !u.contains("blogspot.com")
                && !u.contains("bp.blogspot")) {
            return u;
        }
        String r = u.replaceAll("/(s\\d+|w\\d+-h\\d+|w\\d+|h\\d+)(-[a-z0-9]+)*/", "/s1200/");
        r = r.replaceAll("=(s\\d+|w\\d+-h\\d+)(-[a-z0-9]+)*$", "=s1200");
        return r;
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
                final List<String> resultLabels = new ArrayList<>();
                if (feed.has("entry")) {
                    JSONArray entries = feed.getJSONArray("entry");
                    for (int i = 0; i < entries.length(); i++) {
                        JSONObject e = entries.getJSONObject(i);
                        Post p = new Post();
                        p.title = e.getJSONObject("title").getString("$t");
                        p.date = e.getJSONObject("published").getString("$t").substring(0, 10);

                        String raw = null;
                        String html = null;
                        if (e.has("content")) {
                            html = e.getJSONObject("content").getString("$t");
                            Matcher m = IMG.matcher(html);
                            while (m.find()) {
                                String s = m.group(1);
                                if (s.startsWith("http")) {
                                    raw = s;
                                    break;
                                }
                            }
                        }
                        p.html = html;
                        if (raw == null && e.has("media$thumbnail")) {
                            raw = e.getJSONObject("media$thumbnail").getString("url");
                        }
                        p.image = bigger(raw);

                        if (e.has("category")) {
                            JSONArray cats = e.getJSONArray("category");
                            for (int k = 0; k < cats.length(); k++) {
                                String term = cats.getJSONObject(k).getString("term");
                                p.labels.add(term);
                                if (FAV_LABEL.equalsIgnoreCase(term)) {
                                    p.favourite = true;
                                } else if (!resultLabels.contains(term)) {
                                    resultLabels.add(term);
                                }
                            }
                        }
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
                    for (Post p : result) {
                        PostStore.POSTS.put(p.url, p);
                    }
                    labels.clear();
                    labels.addAll(resultLabels);
                    if (selectedLabel != null && !labels.contains(selectedLabel)) {
                        selectedLabel = null;
                    }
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
        favourites.clear();
        for (Post p : all) {
            if (p.favourite) {
                favourites.add(p);
            }
            boolean labelOk = selectedLabel == null || p.labels.contains(selectedLabel);
            boolean textOk = q.isEmpty() || p.title.toLowerCase().contains(q);
            if (labelOk && textOk) {
                shown.add(p);
            }
        }
        rows.clear();
        rows.add(T_STORY);
        if (!favourites.isEmpty() && selectedLabel == null && q.isEmpty()) {
            rows.add(T_FAV_TITLE);
            rows.add(T_FAV_ROW);
        }
        rows.add(T_CHIPS);
        rows.add(T_SECTION);
        headerCount = rows.size();
        adapter.notifyDataSetChanged();
    }

    private void loadImage(final String url, final ImageView view) {
        imageExecutor.execute(() -> {
            try {
                File file = new File(getCacheDir(),
                        "pic_" + Integer.toHexString(url.hashCode()) + "_" + url.length());
                if (!file.exists()) {
                    File tmp = new File(file.getPath() + ".tmp");
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(20000);
                    InputStream in = c.getInputStream();
                    FileOutputStream out = new FileOutputStream(tmp);
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                    }
                    out.close();
                    in.close();
                    c.disconnect();
                    if (!tmp.renameTo(file)) {
                        tmp.delete();
                    }
                }
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(file.getPath(), bounds);
                int sample = 1;
                while (bounds.outWidth / (sample * 2) >= 1200) {
                    sample *= 2;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                final Bitmap bmp = BitmapFactory.decodeFile(file.getPath(), opts);
                if (bmp != null) {
                    cache.put(url, bmp);
                    handler.post(() -> {
                        if (url.equals(view.getTag())) {
                            view.setImageBitmap(bmp);
                            view.setAlpha(0f);
                            view.animate().alpha(1f).setDuration(220).start();
                        }
                    });
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void showImage(ImageView view, String image) {
        view.animate().cancel();
        view.setAlpha(1f);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setBackgroundColor(0xFF1A1C24);
        view.setTag(image);
        if (image == null) {
            view.setImageDrawable(null);
            return;
        }
        Bitmap cached = cache.get(image);
        if (cached != null) {
            view.setImageBitmap(cached);
        } else {
            view.setImageDrawable(null);
            loadImage(image, view);
        }
    }

    private TextView makeChip(String label, boolean selected) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(14);
        t.setTypeface(t.getTypeface(), Typeface.BOLD);
        t.setPadding(dp(18), dp(10), dp(18), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(22));
        bg.setColor(selected ? 0xFFE3B341 : 0xFF262936);
        t.setBackground(bg);
        t.setTextColor(selected ? 0xFF1A1405 : 0xFFF2F2F5);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(8), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private void bindStory(View v) {
        ((TextView) v.findViewById(R.id.greeting)).setText("As He is, so am I");
        String d = new SimpleDateFormat("EEEE, MMMM d", Locale.ENGLISH)
                .format(new Date()).toUpperCase(Locale.ENGLISH);
        ((TextView) v.findViewById(R.id.dateText)).setText(d);
        v.findViewById(R.id.btnStory).setOnClickListener(x -> openPage(ABOUT_URL, "My story"));
    }

    private void bindFavRow(View v) {
        LinearLayout row = v.findViewById(R.id.favRow);
        row.removeAllViews();
        LayoutInflater inf = LayoutInflater.from(this);
        for (final Post p : favourites) {
            View card = inf.inflate(R.layout.item_fav_card, row, false);
            ImageView img = card.findViewById(R.id.favImage);
            TextView t = card.findViewById(R.id.favTitle);
            t.setText(p.title);
            showImage(img, p.image);
            card.setOnClickListener(x -> openPage(p.url, p.title));
            row.addView(card);
        }
    }

    private void bindChips(View v) {
        LinearLayout row = v.findViewById(R.id.chipRow);
        row.removeAllViews();
        TextView allChip = makeChip("All", selectedLabel == null);
        allChip.setOnClickListener(x -> {
            selectedLabel = null;
            filter();
        });
        row.addView(allChip);
        for (final String label : labels) {
            TextView chip = makeChip(label, label.equals(selectedLabel));
            chip.setOnClickListener(x -> {
                selectedLabel = label;
                filter();
            });
            row.addView(chip);
        }
    }

    private String sectionTitle() {
        if (searchBox.getText().toString().trim().length() > 0) {
            return "Search results";
        }
        if (selectedLabel != null) {
            return selectedLabel;
        }
        return "New posts";
    }

    class SimpleVH extends RecyclerView.ViewHolder {
        SimpleVH(View v) {
            super(v);
        }
    }

    class PostVH extends RecyclerView.ViewHolder {
        ImageView image;
        TextView title;
        TextView date;

        PostVH(View v) {
            super(v);
            image = v.findViewById(R.id.image);
            title = v.findViewById(R.id.title);
            date = v.findViewById(R.id.date);
        }
    }

    class HomeAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        @Override
        public int getItemViewType(int position) {
            if (position < headerCount) {
                return rows.get(position);
            }
            return T_POST;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LayoutInflater inf = LayoutInflater.from(parent.getContext());
            if (type == T_STORY) {
                return new SimpleVH(inf.inflate(R.layout.item_story, parent, false));
            } else if (type == T_FAV_TITLE || type == T_SECTION) {
                return new SimpleVH(inf.inflate(R.layout.item_section, parent, false));
            } else if (type == T_FAV_ROW) {
                return new SimpleVH(inf.inflate(R.layout.item_fav_row, parent, false));
            } else if (type == T_CHIPS) {
                return new SimpleVH(inf.inflate(R.layout.item_chips, parent, false));
            }
            return new PostVH(inf.inflate(R.layout.item_post, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            int type = getItemViewType(position);
            if (type == T_STORY) {
                bindStory(holder.itemView);
            } else if (type == T_FAV_TITLE) {
                ((TextView) holder.itemView).setText("Favourite posts");
            } else if (type == T_FAV_ROW) {
                bindFavRow(holder.itemView);
            } else if (type == T_CHIPS) {
                bindChips(holder.itemView);
            } else if (type == T_SECTION) {
                ((TextView) holder.itemView).setText(sectionTitle());
            } else {
                bindPost((PostVH) holder, shown.get(position - headerCount));
            }
        }

        private void bindPost(PostVH holder, final Post p) {
            holder.title.setText(p.title);
            holder.date.setText(p.date);
            if (p.image == null) {
                holder.image.setTag(null);
                holder.image.setVisibility(View.GONE);
            } else {
                holder.image.setVisibility(View.VISIBLE);
                ViewGroup.LayoutParams lp = holder.image.getLayoutParams();
                if (lp.height != imageHeight) {
                    lp.height = imageHeight;
                    holder.image.setLayoutParams(lp);
                }
                showImage(holder.image, p.image);
            }
            holder.itemView.setOnClickListener(v -> openPage(p.url, p.title));
        }

        @Override
        public int getItemCount() {
            return headerCount + shown.size();
        }
    }
}
