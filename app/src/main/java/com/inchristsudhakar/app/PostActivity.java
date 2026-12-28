package com.inchristsudhakar.app;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Html;
import android.text.TextUtils;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class PostActivity extends AppCompatActivity {

    private static final String BLOG = "https://inchristsudhakar.blogspot.com";

    private WebView web;
    private TextView btnTheme;
    private TextView btnSave;
    private TextView btnListen;
    private MainActivity.Post post;
    private String url;
    private String shareTitle;
    private boolean dark;
    private int zoom;
    private boolean readerMode = false;
    private boolean canSave = false;
    private boolean announceRestore = false;
    private float restoreRatio = 0f;
    private SharedPreferences prefs;
    private SharedPreferences progress;

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean speaking = false;
    private String lastUtterance = "";

    private final UtteranceProgressListener ttsListener = new UtteranceProgressListener() {
        @Override
        public void onStart(String utteranceId) { }

        @Override
        public void onDone(String utteranceId) {
            finishIfLast(utteranceId);
        }

        @Override
        public void onError(String utteranceId) {
            finishIfLast(utteranceId);
        }
    };

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_post);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        url = getIntent().getStringExtra("url");
        shareTitle = getIntent().getStringExtra("title");
        post = url == null ? null : PostStore.POSTS.get(url);
        readerMode = post != null && post.html != null && post.html.length() > 0;
        if (post != null || shareTitle == null) {
            setTitle("InChrist");
        } else {
            setTitle(shareTitle);
        }

        prefs = getSharedPreferences("reader", Context.MODE_PRIVATE);
        progress = getSharedPreferences("progress", Context.MODE_PRIVATE);
        dark = prefs.getBoolean("dark", true);
        zoom = prefs.getInt("zoom", 100);
        restoreRatio = readerMode ? progress.getFloat(url, 0f) : 0f;
        announceRestore = restoreRatio > 0f;

        web = findViewById(R.id.web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setTextZoom(zoom);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String u) {
                if (!readerMode) {
                    return;
                }
                if (restoreRatio > 0f) {
                    final float r = restoreRatio;
                    final boolean announce = announceRestore;
                    restoreRatio = 0f;
                    announceRestore = false;
                    view.postDelayed(() -> {
                        int h = (int) (view.getContentHeight()
                                * getResources().getDisplayMetrics().density);
                        view.scrollTo(0, (int) (r * h));
                        if (announce) {
                            Toast.makeText(PostActivity.this,
                                    "Continuing where you stopped",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }, 900);
                }
                view.postDelayed(() -> canSave = true, 1500);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) {
                    return false;
                }
                Uri uri = request.getUrl();
                String u = uri.toString();
                MainActivity.Post other = PostStore.POSTS.get(u);
                if (other != null && !u.equals(url)) {
                    Intent i = new Intent(PostActivity.this, PostActivity.class);
                    i.putExtra("url", u);
                    i.putExtra("title", other.title);
                    startActivity(i);
                    return true;
                }
                String host = uri.getHost();
                if ("https".equals(uri.getScheme()) && host != null && host.contains("blogspot.")) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(PostActivity.this, "No app found to open this",
                            Toast.LENGTH_SHORT).show();
                }
                return true;
            }
        });

        findViewById(R.id.btnShare).setOnClickListener(v -> share());
        findViewById(R.id.btnSmaller).setOnClickListener(v -> changeZoom(-10));
        findViewById(R.id.btnBigger).setOnClickListener(v -> changeZoom(10));

        btnTheme = findViewById(R.id.btnTheme);
        btnSave = findViewById(R.id.btnSave);
        btnListen = findViewById(R.id.btnListen);
        if (readerMode) {
            updateThemeButton();
            btnTheme.setOnClickListener(v -> toggleTheme());
            updateSaveButton();
            btnSave.setOnClickListener(v -> toggleSave());
            btnListen.setOnClickListener(v -> toggleListen());
            web.setBackgroundColor(dark ? 0xFF0E0F14 : 0xFFFFFFFF);
            loadReader();
        } else {
            btnTheme.setVisibility(View.GONE);
            btnSave.setVisibility(View.GONE);
            btnListen.setVisibility(View.GONE);
            if (url != null && url.startsWith("https://")) {
                web.loadUrl(url);
            }
        }
    }

    private void loadReader() {
        web.loadDataWithBaseURL(BLOG, buildHtml(), "text/html", "UTF-8", null);
    }

    private void updateThemeButton() {
        btnTheme.setText(dark ? "Light" : "Dark");
    }

    private void updateSaveButton() {
        btnSave.setText(SavedStore.isSaved(this, url) ? "Saved \u2713" : "Save");
    }

    private void toggleSave() {
        if (SavedStore.isSaved(this, url)) {
            SavedStore.remove(this, url);
            Toast.makeText(this, "Removed from saved posts", Toast.LENGTH_SHORT).show();
        } else {
            SavedStore.save(this, post);
            Toast.makeText(this, "Saved for later", Toast.LENGTH_SHORT).show();
        }
        updateSaveButton();
    }

    private void toggleTheme() {
        restoreRatio = currentRatio();
        announceRestore = false;
        canSave = false;
        dark = !dark;
        prefs.edit().putBoolean("dark", dark).apply();
        updateThemeButton();
        web.setBackgroundColor(dark ? 0xFF0E0F14 : 0xFFFFFFFF);
        loadReader();
    }

    private void changeZoom(int delta) {
        zoom = Math.max(70, Math.min(180, zoom + delta));
        web.getSettings().setTextZoom(zoom);
        prefs.edit().putInt("zoom", zoom).apply();
    }

    private void share() {
        if (url == null) {
            return;
        }
        String t = post != null ? post.title : shareTitle;
        String text = (t == null ? "" : t + "\n") + url;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, "Share"));
    }

    private void toggleListen() {
        if (speaking) {
            stopSpeaking();
            return;
        }
        if (tts == null) {
            tts = new TextToSpeech(this, status -> {
                if (status == TextToSpeech.SUCCESS) {
                    int r = tts.setLanguage(Locale.ENGLISH);
                    if (r == TextToSpeech.LANG_MISSING_DATA
                            || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Toast.makeText(PostActivity.this,
                                "An English voice is not installed on this phone",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    ttsReady = true;
                    tts.setOnUtteranceProgressListener(ttsListener);
                    speak();
                } else {
                    Toast.makeText(PostActivity.this,
                            "Listening is not available on this phone",
                            Toast.LENGTH_LONG).show();
                }
            });
        } else if (ttsReady) {
            speak();
        }
    }

    private void speak() {
        List<String> chunks = split(plainText(), 3500);
        if (chunks.isEmpty()) {
            Toast.makeText(this, "Nothing to read in this post", Toast.LENGTH_SHORT).show();
            return;
        }
        tts.stop();
        for (int i = 0; i < chunks.size(); i++) {
            tts.speak(chunks.get(i),
                    i == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD,
                    null, "c" + i);
        }
        lastUtterance = "c" + (chunks.size() - 1);
        speaking = true;
        btnListen.setText("Stop");
    }

    private void stopSpeaking() {
        if (tts != null) {
            tts.stop();
        }
        speaking = false;
        btnListen.setText("Listen");
    }

    private void finishIfLast(String id) {
        if (id != null && id.equals(lastUtterance)) {
            runOnUiThread(() -> {
                speaking = false;
                btnListen.setText("Listen");
            });
        }
    }

    private String plainText() {
        String h = post.html == null ? "" : post.html;
        h = h.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ");
        String body = Html.fromHtml(h, Html.FROM_HTML_MODE_LEGACY).toString();
        body = body.replace('\uFFFC', ' ')
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
        return post.title + ".\n\n" + body;
    }

    private List<String> split(String text, int max) {
        List<String> out = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + max, text.length());
            if (end < text.length()) {
                int cut = Math.max(text.lastIndexOf(". ", end), text.lastIndexOf('\n', end));
                if (cut > start + 500) {
                    end = cut + 1;
                }
            }
            String piece = text.substring(start, end).trim();
            if (!piece.isEmpty()) {
                out.add(piece);
            }
            start = end;
        }
        return out;
    }
        private float currentRatio() {
        int h = (int) (web.getContentHeight() * getResources().getDisplayMetrics().density);
        if (h <= 0) {
            return 0f;
        }
        return web.getScrollY() / (float) h;
    }

    private void saveProgress() {
        if (!readerMode || !canSave || url == null) {
            return;
        }
        float ratio = currentRatio();
        if (ratio < 0.03f || ratio > 0.92f) {
            progress.edit().remove(url).apply();
        } else {
            progress.edit().putFloat(url, ratio).apply();
        }
    }

    private boolean sharesLabel(MainActivity.Post p) {
        if (post == null || post.labels == null || p.labels == null) {
            return false;
        }
        for (String l : post.labels) {
            if (!"favourite".equalsIgnoreCase(l) && p.labels.contains(l)) {
                return true;
            }
        }
        return false;
    }

    private List<MainActivity.Post> related() {
        List<MainActivity.Post> pool = new ArrayList<>();
        for (MainActivity.Post p : PostStore.POSTS.values()) {
            if (p.url == null || p.url.equals(url)) {
                continue;
            }
            if (p.date == null || p.date.isEmpty() || p.title == null) {
                continue;
            }
            pool.add(p);
        }
        Collections.sort(pool, (a, b) -> b.date.compareTo(a.date));
        List<MainActivity.Post> out = new ArrayList<>();
        for (MainActivity.Post p : pool) {
            if (out.size() >= 3) {
                break;
            }
            if (sharesLabel(p)) {
                out.add(p);
            }
        }
        for (MainActivity.Post p : pool) {
            if (out.size() >= 3) {
                break;
            }
            if (!out.contains(p)) {
                out.add(p);
            }
        }
        return out;
    }

    private String thumb(String img) {
        if (img == null) {
            return null;
        }
        return img.replace("/s1200/", "/w400-h225-c/").replace("=s1200", "=w400-h225-c");
    }

    private String buildHtml() {
        String bg = dark ? "#0E0F14" : "#FFFFFF";
        String fg = dark ? "#E8E8EE" : "#1B1B1F";
        String sub = dark ? "#9EA2B5" : "#666666";
        String link = dark ? "#E3B341" : "#1A2B5F";
        String cardBg = dark ? "#1A1C24" : "#F1F3F9";
        String body = post.html == null ? "" : post.html;
        body = body.replaceAll("(?i)(src=[\"'])http://", "$1https://");

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset='utf-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1'>");
        sb.append("<style>");
        sb.append("body{margin:0;padding:18px 18px 48px;background:").append(bg)
                .append(";color:").append(fg)
                .append(";font-family:Georgia,'Times New Roman',serif;font-size:18px;")
                .append("line-height:1.75;overflow-wrap:break-word;word-wrap:break-word;}");
        sb.append("h1.t{font-family:Arial,Helvetica,sans-serif;font-size:26px;")
                .append("line-height:1.3;margin:4px 0 6px;}");
        sb.append(".m{font-family:Arial,Helvetica,sans-serif;font-size:13px;color:")
                .append(sub).append(";margin-bottom:18px;}");
        sb.append("img{max-width:100%;height:auto;border-radius:10px;}");
        sb.append("iframe,video,table{max-width:100%;}");
        sb.append("a{color:").append(link).append(";}");
        sb.append(".rel h2{font-family:Arial,Helvetica,sans-serif;font-size:20px;")
                .append("margin:40px 0 8px;}");
        sb.append("a.card{display:flex;align-items:center;text-decoration:none;")
                .append("border-radius:14px;padding:10px;margin:10px 0;background:")
                .append(cardBg).append(";}");
        sb.append("a.card img{width:96px;height:64px;object-fit:cover;")
                .append("border-radius:8px;flex:none;margin-right:12px;}");
        sb.append(".cc{display:block;font-family:Arial,Helvetica,sans-serif;}");
        sb.append(".ct{display:block;font-weight:bold;font-size:16px;line-height:1.3;}");
        sb.append(".cd{display:block;font-size:12px;margin-top:4px;opacity:.7;}");

        if (dark) {
            sb.append("body *{color:").append(fg).append(" !important;}");

            String[] white = {
                    "#ffffff", "#fff;", "rgb(255, 255, 255)", "rgb(255,255,255)",
                    "background-color: white", "background-color:white"
            };
            StringBuilder wList = new StringBuilder();
            for (String w : white) {
                wList.append("[style*='").append(w).append("'],[style*='")
                        .append(w).append("'] *,");
            }
            wList.append("x-none");
            sb.append(wList).append("{background:transparent !important;color:")
                    .append(fg).append(" !important;}");

            sb.append("body a,body a *{color:").append(link).append(" !important;}");
        }

        sb.append("</style></head><body>");
        sb.append("<h1 class='t'>").append(TextUtils.htmlEncode(post.title)).append("</h1>");
        sb.append("<div class='m'>").append(post.date).append("</div>");
        sb.append(body);

        if (post.date != null && !post.date.isEmpty()) {
            List<MainActivity.Post> rel = related();
            if (!rel.isEmpty()) {
                sb.append("<div class='rel'><h2>Keep reading</h2>");
                for (MainActivity.Post p : rel) {
                    sb.append("<a class='card' href='")
                            .append(TextUtils.htmlEncode(p.url)).append("'>");
                    String img = thumb(p.image);
                    if (img != null) {
                        sb.append("<img src='").append(TextUtils.htmlEncode(img)).append("'>");
                    }
                    sb.append("<span class='cc'><span class='ct'>")
                            .append(TextUtils.htmlEncode(p.title))
                            .append("</span><span class='cd'>")
                            .append(p.date)
                            .append("</span></span></a>");
                }
                sb.append("</div>");
            }
        }

        if (dark) {
            sb.append("<script>");
            sb.append("(function(){");
            sb.append("function lum(c){var m=c.match(/[0-9.]+/g);");
            sb.append("if(!m||m.length<3)return null;");
            sb.append("var a=m.length>3?parseFloat(m[3]):1;if(a===0)return null;");
            sb.append("return(0.299*m[0]+0.587*m[1]+0.114*m[2])/255;}");
            sb.append("var els=document.body.getElementsByTagName('*');");
            sb.append("for(var i=0;i<els.length;i++){");
            sb.append("var e=els[i];");
            sb.append("var l=lum(getComputedStyle(e).backgroundColor);");
            sb.append("if(l!==null){");
            sb.append("var col=l>0.5?'#111111':'#F2F2F5';");
            sb.append("e.style.setProperty('color',col,'important');");
            sb.append("var k=e.getElementsByTagName('*');");
            sb.append("for(var j=0;j<k.length;j++){");
            sb.append("k[j].style.setProperty('color',col,'important');}");
            sb.append("}}})();");
            sb.append("</script>");
        }

        sb.append("</body></html>");
        return sb.toString();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        if (speaking) {
            stopSpeaking();
        }
        saveProgress();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.shutdown();
        }
        super.onDestroy();
    }
}
