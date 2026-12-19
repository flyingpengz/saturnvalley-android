package com.flyingpengz.saturnvalley;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;

public final class Setup extends Activity {
    private static final String ORIGIN = "https://setup.invalid/";
    private static final String PACK = "792d8fd80f115ab1fda2fa56931a59f94cbe247146b9dcaf67b2faa524339a87";
    private static final String PICK = "Choose your unmodified US EarthBound ROM (.sfc or .smc).";
    private TextView status;
    private Button choose;
    private File pack;
    private WebView web;
    private byte[] rom;
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    private static String digest(byte[] data, String algorithm) throws Exception {
        byte[] hash = MessageDigest.getInstance(algorithm).digest(data);
        StringBuilder s = new StringBuilder();
        for (byte b : hash) s.append(String.format("%02x", b & 255));
        return s.toString();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        pack = new File(getFilesDir(), "assets.svpack");
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(48, 20, 48, 20);
        panel.setBackgroundColor(Color.rgb(21, 18, 49));
        TextView title = new TextView(this);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setText("SaturnValley");
        title.setTextSize(32);
        title.setTextColor(0xffffd67a);
        panel.addView(title);
        status = new TextView(this);
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 24, 0, 24);
        status.setText(PICK);
        panel.addView(status);
        choose = new Button(this);
        choose.setText("Select ROM");
        choose.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1));
        choose.setTextColor(0xff21193d);
        choose.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffffd67a));
        panel.addView(choose, new LinearLayout.LayoutParams(
                (int)(200 * getResources().getDisplayMetrics().density), -2));
        setContentView(panel);
        if (pack.exists()) {
            try {
                if (pack.length() == 3868269 && PACK.equals(digest(Files.readAllBytes(pack.toPath()), "SHA-256"))) {
                    launch();
                    return;
                }
            } catch (Exception ignored) {}
            status.setText("Game data needs repair. " + PICK);
        }
    }

    private void launch() {
        startActivity(new Intent(this, Game.class));
        finish();
    }

    @Override protected void onActivityResult(int request, int result, Intent intent) {
        super.onActivityResult(request, result, intent);
        if (request != 1 || result != RESULT_OK || intent == null || intent.getData() == null) return;
        choose.setEnabled(false);
        status.setText("Checking ROM…");
        Uri uri = intent.getData();
        new Thread(() -> {
            try (InputStream stream = getContentResolver().openInputStream(uri)) {
                byte[] data = new byte[0x300201];
                int n = 0;
                while (n < data.length) {
                    int count = stream.read(data, n, data.length - n);
                    if (count < 0) break;
                    n += count;
                }
                if (n != 0x300000 && n != 0x300200) throw new IOException();
                byte[] clean = java.util.Arrays.copyOfRange(data, n - 0x300000, n);
                if (!"d67a8ef36ef616bc39306aa1b486e1bd3047815a".equals(digest(clean, "SHA-1")))
                    throw new IOException();
                runOnUiThread(() -> begin(clean));
            } catch (Exception e) {
                runOnUiThread(() -> reset("Could not verify this file. " + PICK));
            }
        }).start();
    }

    private void reset(String message) {
        if (web != null) {
            ((ViewGroup)web.getParent()).removeView(web);
            web.destroy();
            web = null;
        }
        rom = null;
        output.reset();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        choose.setEnabled(true);
        status.setText(message);
    }

    private void begin(byte[] clean) {
        if (isFinishing() || isDestroyed()) return;
        rom = clean;
        status.setText("Preparing offline setup…");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String url = r.getUrl().toString();
                if (url.startsWith(ORIGIN)) {
                    String file = url.substring(ORIGIN.length());
                    if (file.matches("[a-zA-Z0-9_.-]+")) try {
                        String type = file.endsWith(".js") ? "application/javascript" :
                                file.endsWith(".wasm") ? "application/wasm" :
                                file.endsWith(".html") ? "text/html" : "application/octet-stream";
                        InputStream in = file.equals("input.sfc") ? new ByteArrayInputStream(rom) : getAssets().open(file);
                        return new WebResourceResponse(type, null, in);
                    } catch (IOException ignored) {}
                }
                return new WebResourceResponse("text/plain", "UTF-8", null);
            }
        });
        web.addJavascriptInterface(new Importer(), "Setup");
        addContentView(web, new ViewGroup.LayoutParams(1, 1));
        web.loadUrl(ORIGIN + "index.html");
    }

    public final class Importer {
        @JavascriptInterface public void progress(String text) {
            runOnUiThread(() -> status.setText(text + "\nKeep the app open. This can take several minutes."));
        }
        @JavascriptInterface public void part(String data) {
            byte[] chunk = Base64.decode(data, Base64.NO_WRAP);
            if (output.size() + chunk.length <= 3868269) output.write(chunk, 0, chunk.length);
        }
        @JavascriptInterface public void fail() {
            runOnUiThread(() -> reset("Setup failed. Check free space and update Android System WebView."));
        }
        @JavascriptInterface public void done() {
            try {
                byte[] data = output.toByteArray();
                if (!PACK.equals(digest(data, "SHA-256"))) throw new IOException();
                File tmp = new File(getFilesDir(), "assets.tmp");
                Files.write(tmp.toPath(), data);
                Files.move(tmp.toPath(), pack.toPath(), StandardCopyOption.ATOMIC_MOVE);
                runOnUiThread(() -> { reset("Ready"); launch(); });
            } catch (Exception e) { fail(); }
        }
    }
}
