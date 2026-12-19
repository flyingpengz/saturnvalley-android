package com.flyingpengz.saturnvalley;

import android.app.Activity;
import android.content.Intent;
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
    private SetupScene scene;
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
        boolean valid = false;
        if (pack.exists()) {
            try {
                valid = pack.length() == 3868269 && PACK.equals(digest(Files.readAllBytes(pack.toPath()), "SHA-256"));
            } catch (Exception ignored) {
                // Keep the old pack until a new one verifies.
            }
        }
        if (valid && !getIntent().getBooleanExtra("repair", false)) {
            launch();
            return;
        }
        scene = new SetupScene(this);
        status = scene.status;
        scene.heading.setText(pack.exists() ? "Setup & Repair" : "Welcome to SaturnValley");
        scene.choose.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1));
        if (valid) {
            scene.play.setVisibility(View.VISIBLE);
            scene.play.setOnClickListener(v -> launch());
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff161438);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                         insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        root.addView(scene, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        prompt = valid ? "Game data verified. Select a ROM to rebuild it,\nor continue with your current data." :
            pack.exists() ? "Game data needs repair. " + PICK + "\nYour ROM and saves stay unchanged." :
            PICK + "\nYour ROM and saves stay unchanged.";
        android.view.accessibility.AccessibilityManager access =
            getSystemService(android.view.accessibility.AccessibilityManager.class);
        if (access.isEnabled()) status.setText(prompt);
        else status.post(typeText);
    }

    private String prompt;
    private int shown;
    private final Runnable typeText = new Runnable() {
        @Override public void run() {
            status.setText(prompt.substring(0, ++shown));
            if (shown < prompt.length()) status.postDelayed(this, 16);
        }
    };

    @Override protected void onDestroy() {
        if (status != null) status.removeCallbacks(typeText);
        super.onDestroy();
    }

    private void launch() {
        startActivity(new Intent(this, Game.class));
        finish();
    }

    @Override protected void onActivityResult(int request, int result, Intent intent) {
        super.onActivityResult(request, result, intent);
        if (request != 1 || result != RESULT_OK || intent == null || intent.getData() == null) return;
        status.removeCallbacks(typeText);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        scene.busy(true);
        scene.heading.setText("Preparing game data");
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
        scene.heading.setText("Setup & Repair");
        scene.busy(false);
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
