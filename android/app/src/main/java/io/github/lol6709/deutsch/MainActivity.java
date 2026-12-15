package io.github.lol6709.deutsch;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

/** Приложение «Deutsch lernen»: показывает уроки с сайта внутри себя, без браузера. */
public class MainActivity extends Activity {

    private static final String HOST = "6709lol.github.io";
    private static final int REQ_MIC = 7;
    private static final int REQ_NOTIFY = 8;

    private WebView web;
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private SpeechRecognizer rec;
    private String bridgeJs = "";
    private String[] pendingStart = null;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.parseColor("#0F3184"));
        getWindow().setNavigationBarColor(Color.parseColor("#0F3184"));

        bridgeJs = readAsset("bridge.js");
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setTextZoom(100);

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(web, bridgeJs, Collections.singleton("https://" + HOST));
        }

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                String path = u.getPath() == null ? "" : u.getPath();
                if (HOST.equals(u.getHost()) && path.startsWith("/deutsch") && !path.endsWith(".apk")) return false;
                openOutside(u);
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) view.evaluateJavascript(bridgeJs, null);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) {
                    view.loadDataWithBaseURL("https://" + HOST + "/offline", OFFLINE, "text/html", "utf-8", null);
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }
        });

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(Locale.GERMANY);
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
                js("window.__voices&&window.__voices()");
            }
        });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {}
            @Override public void onDone(String id) { js("window.__ttsEnd&&window.__ttsEnd('" + id + "')"); }
            @Override public void onError(String id) { js("window.__ttsEnd&&window.__ttsEnd('" + id + "','synthesis-failed')"); }
            @Override public void onStop(String id, boolean interrupted) { js("window.__ttsEnd&&window.__ttsEnd('" + id + "','interrupted')"); }
        });

        Reminder.channel(this);
        Reminder.schedule(this);

        if (state != null) web.restoreState(state);
        else web.loadUrl(startUrl(getIntent()));
    }

    private String startUrl(Intent i) {
        Uri d = i == null ? null : i.getData();
        if (d != null && HOST.equals(d.getHost())) {
            String u = d.toString();
            return u + (u.contains("?") ? "&" : "?") + "apk=" + BuildConfig.VERSION_CODE;
        }
        return BuildConfig.START_URL;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getData() != null) web.loadUrl(startUrl(intent));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (tts != null) tts.stop();
        stopRec();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        if (rec != null) rec.destroy();
        web.destroy();
        super.onDestroy();
    }

    private void openOutside(Uri u) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException ignored) {}
    }

    private void js(String code) {
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript(code, null); });
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    /* ---------- микрофон ---------- */

    private void startRec(String lang, boolean interim, int max) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingStart = new String[]{lang, String.valueOf(interim), String.valueOf(max)};
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        if (rec != null) { rec.destroy(); rec = null; }
        rec = SpeechRecognizer.createSpeechRecognizer(this);
        rec.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle p) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onEvent(int t, Bundle p) {}

            @Override
            public void onPartialResults(Bundle b) {
                ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (r != null && !r.isEmpty()) js("window.__srPartial&&window.__srPartial(" + JSONObject.quote(r.get(0)) + ")");
            }

            @Override
            public void onResults(Bundle b) {
                ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (r != null && !r.isEmpty()) js("window.__srResult&&window.__srResult(" + new JSONArray(r) + ")");
                js("window.__srEnd&&window.__srEnd()");
            }

            @Override
            public void onError(int code) {
                js("window.__srError&&window.__srError('" + errName(code) + "')");
                js("window.__srEnd&&window.__srEnd()");
            }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, interim);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, Math.max(1, max));
        rec.startListening(i);
    }

    private void stopRec() {
        if (rec != null) rec.stopListening();
    }

    private static String errName(int c) {
        switch (c) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: return "no-speech";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "not-allowed";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "network";
            case SpeechRecognizer.ERROR_AUDIO: return "audio-capture";
            case SpeechRecognizer.ERROR_CLIENT:
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "aborted";
            default: return "unknown";
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_MIC) return;
        String[] p = pendingStart;
        pendingStart = null;
        if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED && p != null) {
            startRec(p[0], Boolean.parseBoolean(p[1]), Integer.parseInt(p[2]));
        } else {
            js("window.__srError&&window.__srError('not-allowed')");
            js("window.__srEnd&&window.__srEnd()");
        }
    }

    /* ---------- мост для страницы ---------- */

    private class Bridge {
        @JavascriptInterface public boolean ttsReady() { return ttsReady; }

        @JavascriptInterface
        public void speak(String text, String lang, float rate, String id) {
            runOnUiThread(() -> {
                if (!ttsReady) { js("window.__ttsEnd&&window.__ttsEnd('" + id + "','synthesis-unavailable')"); return; }
                tts.setLanguage(Locale.forLanguageTag(lang));
                tts.setSpeechRate(Math.max(0.3f, Math.min(2f, rate)));
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id);
            });
        }

        @JavascriptInterface public void stop() { runOnUiThread(() -> { if (tts != null) tts.stop(); }); }

        @JavascriptInterface
        public boolean srAvailable() { return SpeechRecognizer.isRecognitionAvailable(MainActivity.this); }

        @JavascriptInterface
        public void srStart(String lang, boolean interim, int max) { runOnUiThread(() -> startRec(lang, interim, max)); }

        @JavascriptInterface public void srStop() { runOnUiThread(MainActivity.this::stopRec); }

        /** Огонёк для виджета: серия дней, сделано сегодня, цель, выполнена ли цель. */
        @JavascriptInterface
        public void updateWidget(int streak, int done, int goal, boolean met) {
            Store.saveDay(MainActivity.this, streak, done, goal, met);
            StreakWidget.refreshAll(MainActivity.this);
        }

        /** Предложить поставить виджет-огонёк на главный экран (Android 8+). */
        @JavascriptInterface
        public boolean pinWidget() {
            if (Build.VERSION.SDK_INT < 26) return false;
            android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(MainActivity.this);
            if (!m.isRequestPinAppWidgetSupported()) return false;
            return m.requestPinAppWidget(new android.content.ComponentName(MainActivity.this, StreakWidget.class), null, null);
        }

        /** Напоминание позаниматься каждый день в hh:mm. */
        @JavascriptInterface
        public void setReminder(boolean on, int h, int m) {
            Reminder.set(MainActivity.this, on, h, m);
            if (on && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY));
            }
        }
    }

    private static final String OFFLINE = "<!DOCTYPE html><html lang='ru'><head><meta charset='utf-8'>"
            + "<meta name='viewport' content='width=device-width,initial-scale=1'><style>"
            + "body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;"
            + "gap:14px;padding:24px;box-sizing:border-box;background:#0F3184;color:#fff;font-family:sans-serif;text-align:center}"
            + "button{min-height:52px;padding:0 26px;border:0;border-radius:12px;background:#e2001a;color:#fff;font-size:18px;font-weight:700}"
            + "</style></head><body><h2>Нет интернета</h2><p>Для первого запуска нужен интернет. Потом приложение работает и без него.</p>"
            + "<button onclick=\"location.href='https://6709lol.github.io/deutsch/'\">Попробовать ещё раз</button></body></html>";
}
