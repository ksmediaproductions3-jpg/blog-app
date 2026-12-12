package com.inchristsudhakar.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BooksActivity extends AppCompatActivity {

    private static final String BASE =
            "https://raw.githubusercontent.com/ksmediaproductions3-jpg/blog-app/main/";
    private static final String LIST = BASE + "books.json";

    static class Book {
        String title;
        String description;
        String cover;
        String url;
        boolean free = true;
    }

    private final List<Book> books = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ExecutorService imageExecutor = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> cache =
            new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 1024 / 10)) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount() / 1024;
                }
            };

    private BookAdapter adapter;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_books);
        setTitle("Books");
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        empty = findViewById(R.id.empty);
        empty.setText("Loading books...");
        RecyclerView list = findViewById(R.id.bookList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BookAdapter();
        list.setAdapter(adapter);

        load();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private static String resolve(String s) {
        if (s == null || s.trim().isEmpty()) {
            return null;
        }
        s = s.trim();
        if (s.startsWith("http")) {
            return s;
        }
        while (s.startsWith("/")) {
            s = s.substring(1);
        }
        return BASE + s;
    }

    private File listFile() {
        return new File(getFilesDir(), "books.json");
    }

    private void load() {
        executor.execute(() -> {
            String json = null;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(LIST).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(20000);
                BufferedReader r = new BufferedReader(
                        new InputStreamReader(c.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) {
                    sb.append(line).append('\n');
                }
                r.close();
                c.disconnect();
                json = sb.toString();
                FileOutputStream out = new FileOutputStream(listFile());
                out.write(json.getBytes("UTF-8"));
                out.close();
            } catch (Exception e) {
                json = readCache();
            }

            final List<Book> result = new ArrayList<>();
            final boolean failed = json == null;
            if (json != null) {
                try {
                    JSONArray arr = new JSONObject(json).getJSONArray("books");
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        Book b = new Book();
                        b.title = o.optString("title", "Untitled");
                        b.description = o.optString("description", "");
                        b.cover = resolve(o.optString("cover", ""));
                        b.url = resolve(o.optString("url", ""));
                        b.free = o.optBoolean("free", true);
                        result.add(b);
                    }
                } catch (Exception ignored) {
                }
            }
            handler.post(() -> {
                books.clear();
                books.addAll(result);
                adapter.notifyDataSetChanged();
                if (!books.isEmpty()) {
                    empty.setVisibility(View.GONE);
                } else {
                    empty.setVisibility(View.VISIBLE);
                    empty.setText(failed
                            ? "Could not load books. Check your internet and open this page again."
                            : "Books are coming soon.");
                }
            });
        });
    }

    private String readCache() {
        try {
            File f = listFile();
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

    private void loadCover(final String url, final ImageView view) {
        imageExecutor.execute(() -> {
            try {
                File file = new File(getCacheDir(),
                        "book_" + Integer.toHexString(url.hashCode()) + "_" + url.length());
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
                while (bounds.outWidth / (sample * 2) >= 700) {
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
                        }
                    });
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void openLink(String url) {
        if (url == null) {
            Toast.makeText(this, "This book has no link yet", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app found to open this", Toast.LENGTH_SHORT).show();
        }
    }

    class BookVH extends RecyclerView.ViewHolder {
        ImageView cover;
        TextView title;
        TextView desc;
        TextView button;

        BookVH(View v) {
            super(v);
            cover = v.findViewById(R.id.bookCover);
            title = v.findViewById(R.id.bookTitle);
            desc = v.findViewById(R.id.bookDesc);
            button = v.findViewById(R.id.bookButton);
        }
    }

    class BookAdapter extends RecyclerView.Adapter<BookVH> {

        @NonNull
        @Override
        public BookVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new BookVH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_book, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull BookVH h, int position) {
            final Book b = books.get(position);
            h.title.setText(b.title);
            h.desc.setText(b.description);
            h.button.setText(b.free ? "Download" : "Buy");

            h.cover.setTag(b.cover);
            h.cover.setImageDrawable(null);
            if (b.cover != null) {
                Bitmap cached = cache.get(b.cover);
                if (cached != null) {
                    h.cover.setImageBitmap(cached);
                } else {
                    loadCover(b.cover, h.cover);
                }
            }

            View.OnClickListener open = v -> openLink(b.url);
            h.button.setOnClickListener(open);
            h.itemView.setOnClickListener(open);
        }

        @Override
        public int getItemCount() {
            return books.size();
        }
    }
              }
