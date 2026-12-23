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
    // The packs setup must produce. Update these with ebtools (see BUILDING.md).
    private enum Data {
        EARTHBOUND("assets.svpack", 3868269, "792d8fd80f115ab1fda2fa56931a59f94cbe247146b9dcaf67b2faa524339a87"),
        REDUX("redux.svpack", 5985051, "6ea27da47de2139cd4ceb7fc57366d60db55eceb4d1cf8f3a2336103f5cd9ef4");
        final String made, sha;
        final int size;
        Data(String made, int size, String sha) { this.made = made; this.size = size; this.sha = sha; }
    }
    private static final String PICK = "Choose your unmodified US EarthBound ROM (.sfc or .smc).";
    private TextView status;
    private SetupScene scene;
    private File file(Data data) {
        return data == Data.EARTHBOUND ? new File(getFilesDir(), "assets.svpack")
                                       : new File(getFilesDir(), "redux/assets.svpack");
    }
    private boolean ready(Data data) {
        File f = file(data);
        try {
            return f.length() == data.size && data.sha.equals(digest(Files.readAllBytes(f.toPath()), "SHA-256"));
        } catch (Exception e) {
            return false; // Keep the old pack until a new one verifies.
        }
    }
    private boolean redux; // the player chose Redux before it was set up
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
        Intent from = getIntent();
        boolean valid = ready(Data.EARTHBOUND), exists = file(Data.EARTHBOUND).exists();
        redux = from.getBooleanExtra("redux", false);
        if (valid && from.getBooleanExtra("relaunch", false)) {
            View wait = new View(this);
            wait.setBackgroundColor(0xff161438);
            setContentView(wait);
            launch(from.getStringExtra("game"), from.getBooleanExtra("select", false));
            return;
        }
        if (valid && !from.getBooleanExtra("repair", false)) {
            open(new Intent(this, Game.class));
            return;
        }
        scene = new SetupScene(this);
        status = scene.status;
        scene.heading.setText(redux ? "Set up MaternalBound Redux" : exists ? "Setup & Repair" : "Welcome to SaturnValley");
        scene.choose.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1));
        if (valid) {
            scene.play.setVisibility(View.VISIBLE);
            scene.play.setOnClickListener(v -> launch("", redux));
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
        fullScreen();
        prompt = redux ? "Select your EarthBound ROM once to add Redux.\nYour ROM and saves stay unchanged." :
            valid ? "Game data verified. Select a ROM to rebuild it,\nor continue with your current data." :
            exists ? "Game data needs repair. " + PICK + "\nYour ROM and saves stay unchanged." :
            PICK + "\nYour ROM and saves stay unchanged.";
        android.view.accessibility.AccessibilityManager access =
            getSystemService(android.view.accessibility.AccessibilityManager.class);
        if (access.isEnabled()) status.setText(prompt);
        else status.post(typeText);
    }

    private void fullScreen() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
    // The file picker and system dialogs bring the bars back.
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && scene != null) fullScreen();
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

    private void open(Intent game) {
        startActivity(game);
        finish();
    }

    // Start the game in a new process. SDL cannot start twice in one, so let
    // the last one end first.
    private void launch(String game, boolean select) {
        launch(new Intent(this, Game.class).putExtra("game", game).putExtra("select", select),
               android.os.SystemClock.uptimeMillis() + 5000);
    }
    private void launch(Intent game, long deadline) {
        if (isFinishing() || isDestroyed()) return;
        boolean running = false;
        java.util.List<android.app.ActivityManager.RunningAppProcessInfo> all =
            getSystemService(android.app.ActivityManager.class).getRunningAppProcesses();
        if (all != null) for (android.app.ActivityManager.RunningAppProcessInfo p : all)
            running |= p.processName.endsWith(":game");
        if (running && android.os.SystemClock.uptimeMillis() < deadline)
            getWindow().getDecorView().postDelayed(() -> launch(game, deadline), 50);
        else open(game);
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
            if (output.size() + chunk.length <= Data.REDUX.size) output.write(chunk, 0, chunk.length);
        }
        @JavascriptInterface public void fail() {
            runOnUiThread(() -> {
                boolean playable = ready(Data.EARTHBOUND);
                reset(playable ? "EarthBound is ready, but Redux could not be set up.\nCheck free space and try again, or continue." :
                    "Setup failed. Check free space and update Android System WebView.");
                if (!playable) return;
                scene.play.setVisibility(View.VISIBLE);
                scene.play.setOnClickListener(v -> launch("", false));
            });
        }
        @JavascriptInterface public void done(String name) {
            byte[] made = output.toByteArray();
            output.reset();
            try {
                for (Data data : Data.values()) {
                    if (!data.made.equals(name) || !data.sha.equals(digest(made, "SHA-256"))) continue;
                    File to = file(data), tmp = new File(to.getPath() + ".tmp");
                    to.getParentFile().mkdirs();
                    Files.write(tmp.toPath(), made);
                    Files.move(tmp.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE);
                }
            } catch (Exception e) {
                android.util.Log.w("SaturnValley", "Could not store " + name, e);
            }
        }
        @JavascriptInterface public void finish() {
            if (!ready(Data.EARTHBOUND) || !ready(Data.REDUX)) {
                fail();
                return;
            }
            runOnUiThread(() -> { reset("Ready"); launch(redux ? "redux" : "", false); });
        }
    }
}
