package com.inchristsudhakar.app;

import android.Manifest;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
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
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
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
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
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
    private static final String PAGES_FEED = BLOG + "/feeds/pages/default?alt=json";
    private static final String VERSES_URL =
            "https://raw.githubusercontent.com/ksmediaproductions3-jpg/blog-app/main/verses.json";
    private static final String ANNOUNCE_URL =
            "https://raw.githubusercontent.com/ksmediaproductions3-jpg/blog-app/main/announcement.json";
    private static final String ABOUT_URL = BLOG + "/p/about.html";
    private static final String CONTACT_URL = BLOG + "/p/contact.html";
    private static final String EMAIL = "sudhakarkotha65@gmail.com";
    private static final String INSTAGRAM = "https://instagram.com/inchristsudhakar";
    private static final String FAV_LABEL = "favourite";

    private static final Pattern IMG = Pattern.compile(
            "<img[^>]+src\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    private static final int MODE_HOME = 0;
    private static final int MODE_TOPICS = 1;
    private static final int MODE_FAVS = 2;
    private static final int MODE_LIBRARY = 3;

    private static final int T_STORY = 0;
    private static final int T_SECTION = 1;
    private static final int T_FAV_ROW = 2;
    private static final int T_CHIPS = 3;
    private static final int T_POST = 4;
    private static final int T_TOPIC = 5;
    private static final int T_NOTE = 6;
    private static final int T_SKELETON = 7;
    private static final int T_VERSE = 8;
    private static final int T_BANNER = 9;

    static class Post {
        String title;
        String date;
        String url;
        String image;
        String html;
        boolean favourite = false;
        List<String> labels = new ArrayList<>();
    }

    static class Item {
        final int type;
        Post post;
        String text;
        String sub;
        String label;

        Item(int type) {
            this.type = type;
        }
    }

    private final List<Post> all = new ArrayList<>();
    private final List<Post> shown = new ArrayList<>();
    private final List<Post> favourites = new ArrayList<>();
    private final List<Post> pages = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private List<Post> savedPosts = new ArrayList<>();
    private int mode = MODE_HOME;
    private int imageHeight = 0;
    private boolean loading = true;
    private String selectedLabel = null;
    private String verseText = "Herein is our love made perfect, that we may have boldness "
            + "in the day of judgment: because as he is, so are we in this world.";
    private String verseRef = "1 John 4:17";
    private boolean bannerOn = false;
    private String bannerId = "";
    private String bannerTitle = "";
    private String bannerMessage = "";
    private String bannerLink = "";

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
    private RecyclerView list;
    private SwipeRefreshLayout refresh;
    private EditText searchBox;
    private TextView[] tabs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.Theme_InChrist);
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        setContentView(R.layout.activity_main);

        imageHeight = (getResources().getDisplayMetrics().widthPixels - dp(40)) * 9 / 16;

        refresh = findViewById(R.id.refresh);
        searchBox = findViewById(R.id.searchBox);
        list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HomeAdapter();
        list.setAdapter(adapter);

        refresh.setColorSchemeColors(0xFFE3B341);
        refresh.setProgressBackgroundColorSchemeColor(0xFF1A1C24);
        refresh.setOnRefreshListener(this::load);

        findViewById(R.id.btnSearch).setOnClickListener(v -> toggleSearch());
        findViewById(R.id.btnProfile).setOnClickListener(v -> showSheet());

        tabs = new TextView[]{
                findViewById(R.id.tabHome), findViewById(R.id.tabTopics),
                findViewById(R.id.tabFavs), findViewById(R.id.tabLibrary)
        };
        for (int i = 0; i < tabs.length; i++) {
            final int m = i;
            tabs[i].setOnClickListener(v -> setMode(m));
        }
        updateTabs();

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
        loadVerse();
        loadPages();
        loadBanner();
        UpdateChecker.check(this);
        NewPostService.schedule(this);
        if (!tourDone()) {
            startActivity(new Intent(this, WelcomeActivity.class));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mode == MODE_LIBRARY) {
            refreshSaved();
            filter();
        }
        if (tourDone()) {
            askNotificationPermission();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (mode != MODE_HOME) {
            setMode(MODE_HOME);
        } else {
            super.onBackPressed();
        }
    }

    private boolean tourDone() {
        return getSharedPreferences("app", MODE_PRIVATE).getBoolean("tour_done", false);
    }

    private void askNotificationPermission() {
        android.content.SharedPreferences p = getSharedPreferences("notify", MODE_PRIVATE);
        if (p.getBoolean("asked", false)) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            p.edit().putBoolean("asked", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 77);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void updateTabs() {
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setTextColor(i == mode ? 0xFFE3B341 : 0xFF9EA2B5);
        }
    }

    private void refreshSaved() {
        savedPosts = SavedStore.loadAll(this);
        for (Post p : savedPosts) {
            if (!PostStore.POSTS.containsKey(p.url)) {
                PostStore.POSTS.put(p.url, p);
            }
        }
    }

    private void setMode(int m) {
        if (m != MODE_HOME) {
            closeSearch();
        }
        mode = m;
        if (m == MODE_LIBRARY) {
            refreshSaved();
        }
        updateTabs();
        filter();
        list.scrollToPosition(0);
    }

    private void closeSearch() {
        if (searchBox.getVisibility() == View.VISIBLE) {
            searchBox.setText("");
            searchBox.setVisibility(View.GONE);
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        }
    }

    private void toggleSearch() {
        if (searchBox.getVisibility() == View.VISIBLE) {
            closeSearch();
            return;
        }
        if (mode != MODE_HOME) {
            setMode(MODE_HOME);
        }
        searchBox.setVisibility(View.VISIBLE);
        searchBox.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.showSoftInput(searchBox, 0);
    }

    private void openPage(String url, String title) {
        Intent i = new Intent(this, PostActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", title);
        startActivity(i);
    }

    private String pageUrl(String key, String fallback) {
        for (Post p : pages) {
            if (p.title != null && p.title.toLowerCase().contains(key)) {
                return p.url;
            }
        }
        return fallback;
    }

    private void openOutside(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app found to open this", Toast.LENGTH_SHORT).show();
        }
    }

    private void openLink(String link, String title) {
        if (link == null || !link.startsWith("https://")) {
            return;
        }
        if (link.startsWith(BLOG)) {
            openPage(link, title);
        } else {
            openOutside(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
        }
    }

    private void showSheet() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View v = getLayoutInflater().inflate(R.layout.sheet_actions, null);
        d.setContentView(v);

        try {
            View booksRow = v.findViewById(R.id.rowBooks);
            ViewGroup inner = (ViewGroup) ((ViewGroup) booksRow).getChildAt(1);
            ((TextView) inner.getChildAt(1)).setText("Read and download my books");
        } catch (Exception ignored) {
        }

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
            openPage(pageUrl("contact", CONTACT_URL), "Contact");
        });
        v.findViewById(R.id.rowAbout).setOnClickListener(x -> {
            d.dismiss();
            openPage(pageUrl("about", ABOUT_URL), "About");
        });
        v.findViewById(R.id.rowBooks).setOnClickListener(x -> {
            d.dismiss();
            startActivity(new Intent(MainActivity.this, BooksActivity.class));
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

    private String fetch(String address) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(address).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line).append('\n');
        }
        reader.close();
        conn.disconnect();
        return sb.toString();
    }

    private File feedFile() {
        return new File(getFilesDir(), "feed.json");
    }

    private File verseFile() {
        return new File(getFilesDir(), "verses.json");
    }

    private File pagesFile() {
        return new File(getFilesDir(), "pages.json");
    }

    private void writeText(File f, String text) {
        try {
            FileOutputStream out = new FileOutputStream(f);
            out.write(text.getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {
        }
    }

    private String readText(File f) {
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

    private void parseFeed(String json, List<Post> result, List<String> resultLabels)
            throws Exception {
        JSONObject feed = new JSONObject(json).getJSONObject("feed");
        if (!feed.has("entry")) {
            return;
        }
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

    private void load() {
        executor.execute(() -> {
            String json = null;
            boolean offline = false;
            try {
                json = fetch(FEED);
                writeText(feedFile(), json);
            } catch (Exception ex) {
                json = readText(feedFile());
                offline = true;
            }
            if (json == null) {
                handler.post(() -> {
                    loading = false;
                    refresh.setRefreshing(false);
                    filter();
                    Toast.makeText(MainActivity.this,
                            "Could not load posts. Check your internet and pull down to retry.",
                            Toast.LENGTH_LONG).show();
                });
                return;
            }
            final List<Post> result = new ArrayList<>();
            final List<String> resultLabels = new ArrayList<>();
            try {
                parseFeed(json, result, resultLabels);
            } catch (Exception ex) {
                handler.post(() -> {
                    loading = false;
                    refresh.setRefreshing(false);
                    filter();
                    Toast.makeText(MainActivity.this,
                            "Could not read the posts. Pull down to retry.",
                            Toast.LENGTH_LONG).show();
                });
                return;
            }
            final boolean wasOffline = offline;
            handler.post(() -> {
                loading = false;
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
                if (!wasOffline && !result.isEmpty()) {
                    NewPostService.markSeen(MainActivity.this, result.get(0).url);
                }
                filter();
                refresh.setRefreshing(false);
                if (wasOffline) {
                    Toast.makeText(MainActivity.this,
                            "No internet. Showing your last saved copy.",
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void loadPages() {
        executor.execute(() -> {
            String json = null;
            try {
                json = fetch(PAGES_FEED);
                writeText(pagesFile(), json);
            } catch (Exception e) {
                json = readText(pagesFile());
            }
            if (json == null) {
                return;
            }
            try {
                final List<Post> result = new ArrayList<>();
                JSONObject feed = new JSONObject(json).getJSONObject("feed");
                if (feed.has("entry")) {
                    JSONArray entries = feed.getJSONArray("entry");
                    for (int i = 0; i < entries.length(); i++) {
                        JSONObject e = entries.getJSONObject(i);
                        Post p = new Post();
                        p.title = e.getJSONObject("title").getString("$t");
                        p.date = "";
                        p.html = e.has("content")
                                ? e.getJSONObject("content").getString("$t") : "";
                        JSONArray links = e.getJSONArray("link");
                        for (int j = 0; j < links.length(); j++) {
                            JSONObject l = links.getJSONObject(j);
                            if ("alternate".equals(l.getString("rel"))) {
                                p.url = l.getString("href");
                            }
                        }
                        if (p.url != null && p.html.length() > 0) {
                            result.add(p);
                        }
                    }
                }
                handler.post(() -> {
                    pages.clear();
                    pages.addAll(result);
                    for (Post p : result) {
                        PostStore.POSTS.put(p.url, p);
                    }
                });
            } catch (Exception ignored) {
            }
        });
    }

    private void loadVerse() {
        executor.execute(() -> {
            String json = null;
            try {
                json = fetch(VERSES_URL);
                writeText(verseFile(), json);
            } catch (Exception e) {
                json = readText(verseFile());
            }
            if (json == null) {
                return;
            }
            try {
                JSONArray arr = new JSONObject(json).getJSONArray("verses");
                if (arr.length() == 0) {
                    return;
                }
                Calendar cal = Calendar.getInstance();
                int idx = (cal.get(Calendar.YEAR) * 366 + cal.get(Calendar.DAY_OF_YEAR))
                        % arr.length();
                JSONObject o = arr.getJSONObject(idx);
                final String t = o.getString("text");
                final String ref = o.getString("ref");
                handler.post(() -> {
                    verseText = t;
                    verseRef = ref;
                    filter();
                });
            } catch (Exception ignored) {
            }
        });
    }

    private void loadBanner() {
        executor.execute(() -> {
            try {
                JSONObject o = new JSONObject(fetch(ANNOUNCE_URL));
                final boolean on = o.optBoolean("enabled", false);
                final String id = o.optString("id", "");
                final String t = o.optString("title", "");
                final String m = o.optString("message", "");
                final String l = o.optString("link", "");
                final String dismissed = getSharedPreferences("app", MODE_PRIVATE)
                        .getString("banner_dismissed", "");
                handler.post(() -> {
                    bannerId = id;
                    bannerTitle = t;
                    bannerMessage = m;
                    bannerLink = l;
                    bannerOn = on && !m.isEmpty() && !id.isEmpty() && !id.equals(dismissed);
                    filter();
                });
            } catch (Exception ignored) {
            }
        });
    }

    private Item textItem(int type, String text) {
        Item i = new Item(type);
        i.text = text;
        return i;
    }

    private Item postItem(Post p) {
        Item i = new Item(T_POST);
        i.post = p;
        return i;
    }

    private Item topicItem(String text, String sub, String label) {
        Item i = new Item(T_TOPIC);
        i.text = text;
        i.sub = sub;
        i.label = label;
        return i;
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

        items.clear();
        if (mode == MODE_HOME) {
            items.add(new Item(T_STORY));
            if (bannerOn && q.isEmpty()) {
                items.add(new Item(T_BANNER));
            }
            if (q.isEmpty()) {
                items.add(new Item(T_VERSE));
            }
            if (!favourites.isEmpty() && selectedLabel == null && q.isEmpty()) {
                items.add(textItem(T_SECTION, "Favourite posts"));
                items.add(new Item(T_FAV_ROW));
            }
            items.add(new Item(T_CHIPS));
            items.add(textItem(T_SECTION, sectionTitle()));
            for (Post p : shown) {
                items.add(postItem(p));
            }
            if (all.isEmpty() && loading) {
                items.add(new Item(T_SKELETON));
                items.add(new Item(T_SKELETON));
                items.add(new Item(T_SKELETON));
            } else if (all.isEmpty()) {
                items.add(textItem(T_NOTE, "Could not load posts. Pull down to try again."));
            } else if (shown.isEmpty()) {
                items.add(textItem(T_NOTE, "No posts found."));
            }
        } else if (mode == MODE_TOPICS) {
            items.add(textItem(T_SECTION, "Topics"));
            for (String label : labels) {
                int count = 0;
                for (Post p : all) {
                    if (p.labels.contains(label)) {
                        count++;
                    }
                }
                items.add(topicItem(label, count + (count == 1 ? " post" : " posts"), label));
            }
            if (labels.isEmpty()) {
                items.add(textItem(T_NOTE, "Topics will appear here."));
            }
        } else if (mode == MODE_FAVS) {
            items.add(textItem(T_SECTION, "Favourite posts"));
            for (Post p : favourites) {
                items.add(postItem(p));
            }
            if (favourites.isEmpty()) {
                items.add(textItem(T_NOTE, "No favourite posts yet."));
            }
        } else {
            items.add(textItem(T_SECTION, "Saved for later"));
            if (savedPosts.isEmpty()) {
                items.add(textItem(T_NOTE,
                        "Open any post and tap Save. It will stay here, even without internet."));
            } else {
                for (Post p : savedPosts) {
                    items.add(postItem(p));
                }
            }
            items.add(textItem(T_SECTION, "Books"));
            items.add(topicItem("My books", "Read and download my books", null));
            items.add(textItem(T_SECTION, "App"));
            items.add(topicItem("Settings and about",
                    "Notifications, reading mode, share and feedback", "#settings"));
            items.add(topicItem("Privacy policy",
                    "How the app treats your information", "#privacy"));
            items.add(topicItem("Welcome tour",
                    "See what the app can do", "#tour"));
        }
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
        v.findViewById(R.id.btnStory).setOnClickListener(x ->
                openPage(pageUrl("story", pageUrl("about", ABOUT_URL)), "My story"));
    }

    private void bindBanner(View v) {
        ((TextView) v.findViewById(R.id.bannerTitle)).setText(bannerTitle);
        ((TextView) v.findViewById(R.id.bannerMessage)).setText(bannerMessage);
        TextView action = v.findViewById(R.id.bannerAction);
        if (bannerLink.startsWith("https://")) {
            action.setVisibility(View.VISIBLE);
            action.setOnClickListener(x -> openLink(bannerLink, bannerTitle));
        } else {
            action.setVisibility(View.GONE);
        }
        v.findViewById(R.id.bannerClose).setOnClickListener(x -> {
            getSharedPreferences("app", MODE_PRIVATE).edit()
                    .putString("banner_dismissed", bannerId).apply();
            bannerOn = false;
            filter();
        });
    }

    private void bindVerse(View v) {
        ((TextView) v.findViewById(R.id.verseText))
                .setText("\u201C" + verseText + "\u201D");
        ((TextView) v.findViewById(R.id.verseRef)).setText(verseRef);
        v.findViewById(R.id.verseShare).setOnClickListener(x -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT,
                    verseText + "\n" + verseRef + "\n\nFrom the InChrist app");
            startActivity(Intent.createChooser(i, "Share"));
        });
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
            return items.get(position).type;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LayoutInflater inf = LayoutInflater.from(parent.getContext());
            if (type == T_STORY) {
                return new SimpleVH(inf.inflate(R.layout.item_story, parent, false));
            } else if (type == T_BANNER) {
                return new SimpleVH(inf.inflate(R.layout.item_banner, parent, false));
            } else if (type == T_VERSE) {
                return new SimpleVH(inf.inflate(R.layout.item_verse, parent, false));
            } else if (type == T_SECTION) {
                return new SimpleVH(inf.inflate(R.layout.item_section, parent, false));
            } else if (type == T_FAV_ROW) {
                return new SimpleVH(inf.inflate(R.layout.item_fav_row, parent, false));
            } else if (type == T_CHIPS) {
                return new SimpleVH(inf.inflate(R.layout.item_chips, parent, false));
            } else if (type == T_TOPIC) {
                return new SimpleVH(inf.inflate(R.layout.item_topic, parent, false));
            } else if (type == T_NOTE) {
                return new SimpleVH(inf.inflate(R.layout.item_note, parent, false));
            } else if (type == T_SKELETON) {
                return new SimpleVH(inf.inflate(R.layout.item_skeleton, parent, false));
            }
            return new PostVH(inf.inflate(R.layout.item_post, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            final Item it = items.get(position);
            if (it.type == T_STORY) {
                bindStory(holder.itemView);
            } else if (it.type == T_BANNER) {
                bindBanner(holder.itemView);
            } else if (it.type == T_VERSE) {
                bindVerse(holder.itemView);
            } else if (it.type == T_SECTION || it.type == T_NOTE) {
                ((TextView) holder.itemView).setText(it.text);
            } else if (it.type == T_FAV_ROW) {
                bindFavRow(holder.itemView);
            } else if (it.type == T_CHIPS) {
                bindChips(holder.itemView);
            } else if (it.type == T_SKELETON) {
                AlphaAnimation pulse = new AlphaAnimation(0.45f, 1f);
                pulse.setDuration(800);
                pulse.setRepeatMode(Animation.REVERSE);
                pulse.setRepeatCount(Animation.INFINITE);
                holder.itemView.startAnimation(pulse);
            } else if (it.type == T_TOPIC) {
                View v = holder.itemView;
                ((TextView) v.findViewById(R.id.topicName)).setText(it.text);
                ((TextView) v.findViewById(R.id.topicSub)).setText(it.sub);
                v.setOnClickListener(x -> {
                    if ("#settings".equals(it.label)) {
                        startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                    } else if ("#privacy".equals(it.label)) {
                        startActivity(new Intent(MainActivity.this, PrivacyActivity.class));
                    } else if ("#tour".equals(it.label)) {
                        startActivity(new Intent(MainActivity.this, WelcomeActivity.class));
                    } else if (it.label != null) {
                        selectedLabel = it.label;
                        setMode(MODE_HOME);
                    } else {
                        startActivity(new Intent(MainActivity.this, BooksActivity.class));
                    }
                });
            } else {
                bindPost((PostVH) holder, it.post);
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
            return items.size();
        }
    }
}
