package com.loomy.replyhelper;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapRegionDecoder;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * 言外之意 · 高情商回复
 * 纯本地 WebView 外壳：页面在 assets/index.html，不申请联网权限。
 */
public class MainActivity extends Activity {

    private static final int REQ_FILE = 1001;
    private static final String TAG = "LoomyOCR";
    private static final String HOME = "file:///android_asset/index.html";
    private static final int CREAM = Color.parseColor("#FBF7F2");

    private WebView web;
    private ValueCallback<Uri[]> pendingFiles;
    private long lastBackAt = 0L;
    private TextRecognizer recognizer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        web.setBackgroundColor(CREAM);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setTextZoom(100);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            s.setSafeBrowsingEnabled(false);
        }

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");

        try {
            recognizer = TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
        } catch (Throwable t) {
            Log.e(TAG, "init recognizer failed", t);
            recognizer = null;
        }

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String scheme = u == null ? null : u.getScheme();
                if (scheme != null && (scheme.startsWith("http") || scheme.startsWith("mailto") || scheme.startsWith("tel"))) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (Exception ignored) {
                    }
                    return true;
                }
                return false;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (pendingFiles != null) {
                    pendingFiles.onReceiveValue(null);
                }
                pendingFiles = callback;
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("image/*");
                if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                try {
                    startActivityForResult(Intent.createChooser(pick, "选聊天截图"), REQ_FILE);
                } catch (Exception e) {
                    pendingFiles = null;
                    return false;
                }
                return true;
            }
        });

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(CREAM);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // 统一沉浸式：内容铺到状态栏/导航栏下面，再自己把边距让出来
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            w.setDecorFitsSystemWindows(false);
        } else {
            int ui = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                ui |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            w.getDecorView().setSystemUiVisibility(ui);
        }
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Insets bars = insets.getInsets(
                            WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                    v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                    return WindowInsets.CONSUMED;
                }
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
                return insets.consumeSystemWindowInsets();
            }
        });
        setContentView(root);

        web.loadUrl(HOME);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE && pendingFiles != null) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                ClipData clip = data.getClipData();
                if (clip != null && clip.getItemCount() > 0) {
                    results = new Uri[clip.getItemCount()];
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        results[i] = clip.getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            pendingFiles.onReceiveValue(results);
            pendingFiles = null;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackAt < 2000) {
            super.onBackPressed();
            return;
        }
        lastBackAt = now;
        Toast.makeText(this, "再按一次退出", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        if (recognizer != null) {
            recognizer.close();
            recognizer = null;
        }
        if (web != null) {
            web.removeJavascriptInterface("AndroidBridge");
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    /* ---------- 本地文字识别（ML Kit 中文模型，离线） ---------- */

    private static final int MAX_WIDTH = 1440;    // 识别宽度上限（手机截图 1080 一般不缩）
    private static final int TILE_HEIGHT = 1500;  // 长截图分块高度（原图像素）
    private static final int TILE_OVERLAP = 160;  // 相邻块重叠，免得把一行字切断
    private static final int MAX_TILES = 40;

    private static class OcrState {
        BitmapRegionDecoder dec;
        JSONArray out = new JSONArray();
        int index = 0;
        int total = 1;
        int width = 0;
        int height = 0;
        int step = 1;
        int tileH = 1;
        int sample = 1;
        int failed = 0;
        String lastError = null;
    }

    private byte[] dataUrlToBytes(String dataUrl) {
        try {
            int comma = dataUrl.indexOf(',');
            String b64 = comma >= 0 ? dataUrl.substring(comma + 1) : dataUrl;
            return Base64.decode(b64, Base64.DEFAULT);
        } catch (Throwable t) {
            Log.e(TAG, "dataUrl decode failed", t);
            return null;
        }
    }

    /** 长截图不整张缩小（字会糊），而是保持原分辨率切成一块一块分别识字。 */
    private void recognize(String dataUrl) {
        final byte[] bytes = dataUrlToBytes(dataUrl);
        if (bytes == null) {
            callOcrFail("图片读不出来");
            return;
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        int w = bounds.outWidth, h = bounds.outHeight;
        if (w <= 0 || h <= 0) {
            callOcrFail("图片读不出来");
            return;
        }
        int sample = 1;
        while (w / sample > MAX_WIDTH) sample *= 2;

        OcrState st = new OcrState();
        st.width = w;
        st.height = h;
        st.sample = sample;
        st.tileH = TILE_HEIGHT * sample;
        st.step = Math.max(1, st.tileH - TILE_OVERLAP * sample);
        if (h <= st.tileH) {
            st.total = 1;
        } else {
            st.total = (int) Math.ceil((h - TILE_OVERLAP * sample) / (double) st.step);
        }
        if (st.total > MAX_TILES) st.total = MAX_TILES;

        try {
            st.dec = BitmapRegionDecoder.newInstance(bytes, 0, bytes.length, false);
        } catch (Throwable t) {
            Log.e(TAG, "region decoder failed", t);
            st.dec = null;
        }
        if (st.dec == null) {
            callOcrFail("图片打不开");
            return;
        }
        processTile(st);
    }

    private void processTile(final OcrState st) {
        if (st.index >= st.total) {
            finishOcr(st);
            return;
        }
        int y0 = st.index * st.step;
        if (y0 >= st.height) {
            finishOcr(st);
            return;
        }
        int y1 = Math.min(st.height, y0 + st.tileH);
        Bitmap tile = null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = st.sample;
            tile = st.dec.decodeRegion(new Rect(0, y0, st.width, y1), o);
        } catch (Throwable t) {
            Log.e(TAG, "decodeRegion failed", t);
        }
        if (tile == null) {
            st.index++;
            processTile(st);
            return;
        }
        final Bitmap bmp = tile;
        recognizer.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener(new com.google.android.gms.tasks.OnSuccessListener<Text>() {
                    @Override
                    public void onSuccess(Text text) {
                        appendBlocks(text, bmp.getWidth(), st.out);
                        bmp.recycle();
                        st.index++;
                        processTile(st);
                    }
                })
                .addOnFailureListener(new com.google.android.gms.tasks.OnFailureListener() {
                    @Override
                    public void onFailure(Exception e) {
                        Log.e(TAG, "ocr tile failed", e);
                        st.failed++;
                        st.lastError = e.getMessage() == null ? "识别失败" : e.getMessage();
                        bmp.recycle();
                        st.index++;
                        processTile(st);
                    }
                });
    }

    private void finishOcr(OcrState st) {
        try {
            if (st.dec != null) st.dec.recycle();
        } catch (Throwable ignored) {
        }
        if (st.out.length() == 0 && st.failed > 0) {
            callOcrFail(st.lastError);
        } else {
            callOcrDone(st.out.toString());
        }
    }

    /** 把识别结果整理成聊天记录：按气泡左右位置分出「对方」和「我」，重叠块里的重复行去掉。 */
    private void appendBlocks(Text result, int imageWidth, JSONArray out) {
        for (Text.TextBlock block : result.getTextBlocks()) {
            String txt = block.getText() == null ? "" : block.getText().trim();
            if (txt.isEmpty()) continue;
            if (isRecentDuplicate(out, txt)) continue;
            String side = "";
            Rect r = block.getBoundingBox();
            if (r != null && imageWidth > 0) {
                float cx = (r.left + r.right) / 2f / imageWidth;
                if (cx < 0.42f) side = "对方";
                else if (cx > 0.58f) side = "我";
            }
            JSONObject o = new JSONObject();
            try {
                o.put("t", txt);
                o.put("s", side);
            } catch (JSONException ignored) {
            }
            out.put(o);
        }
    }

    private boolean isRecentDuplicate(JSONArray out, String txt) {
        String norm = txt.replaceAll("\\s+", "");
        int from = Math.max(0, out.length() - 16);
        for (int i = out.length() - 1; i >= from; i--) {
            JSONObject o = out.optJSONObject(i);
            if (o == null) continue;
            String t = o.optString("t", "").replaceAll("\\s+", "");
            if (norm.equals(t)) return true;
        }
        return false;
    }

    private void callOcrDone(String json) {
        if (web == null) return;
        web.evaluateJavascript("window.__ocrDone && window.__ocrDone(" + JSONObject.quote(json) + ")", null);
    }

    private void callOcrFail(String msg) {
        if (web == null) return;
        web.evaluateJavascript("window.__ocrFail && window.__ocrFail(" + JSONObject.quote(msg) + ")", null);
    }

    /** 给网页用的原生桥：剪贴板读写。 */
    private class Bridge {
        @JavascriptInterface
        public String getClipboard() {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm == null || !cm.hasPrimaryClip()) return "";
                ClipData clip = cm.getPrimaryClip();
                if (clip == null || clip.getItemCount() == 0) return "";
                CharSequence cs = clip.getItemAt(0).coerceToText(MainActivity.this);
                return cs == null ? "" : cs.toString();
            } catch (Throwable t) {
                return "";
            }
        }

        @JavascriptInterface
        public void setClipboard(final String text) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("高情商回复", text == null ? "" : text));
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
        }

        /** 识别一张截图里的文字（dataUrl 形式传进来），结果通过 window.__ocrDone 回调。 */
        @JavascriptInterface
        public void ocr(final String dataUrl) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (recognizer == null) {
                        callOcrFail("识字引擎没启动起来");
                        return;
                    }
                    recognize(dataUrl);
                }
            });
        }
    }
}
