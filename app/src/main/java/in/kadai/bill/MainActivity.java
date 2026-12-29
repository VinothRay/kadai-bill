package in.kadai.bill;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.AtomicFile;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;

/** Shows the billing page from assets and gives it speech, storage and sharing. */
public class MainActivity extends Activity implements RecognitionListener {
    private WebView web;
    private SpeechRecognizer speech;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("https".equals(u.getScheme())) open(new Intent(Intent.ACTION_VIEW, u));
                return true; // only the bundled page ever loads in here
            }
        });
        web.addJavascriptInterface(new Bridge(), "Kadai");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private void open(Intent i) {
        try { startActivity(i); } catch (ActivityNotFoundException ignored) { }
    }

    /** kind: partial, final, error, end */
    private void send(String kind, List<String> texts) {
        web.evaluateJavascript("window.onVoice&&onVoice('" + kind + "'," + new JSONArray(texts) + ")", null);
    }

    private void fail(String error) {
        send("error", Collections.singletonList(error));
        send("end", Collections.emptyList());
    }

    private void listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { fail("service-not-allowed"); return; }
        if (speech == null) {
            speech = SpeechRecognizer.createSpeechRecognizer(this);
            speech.setRecognitionListener(this);
        }
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        speech.startListening(i);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) listen(); else fail("not-allowed");
    }

    @Override public void onPartialResults(Bundle b) {
        ArrayList<String> t = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (t != null && !t.isEmpty() && !t.get(0).isEmpty()) send("partial", t);
    }
    @Override public void onResults(Bundle b) {
        ArrayList<String> t = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (t != null && !t.isEmpty()) send("final", t);
        send("end", Collections.emptyList());
    }
    @Override public void onError(int e) {
        switch (e) {
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
            case SpeechRecognizer.ERROR_SERVER: fail("network"); break;
            case SpeechRecognizer.ERROR_AUDIO: fail("audio-capture"); break;
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: fail("not-allowed"); break;
            case 12: case 13: fail("language-not-supported"); break; // Tamil not supported / not downloaded
            default: fail("no-speech");
        }
    }
    @Override public void onReadyForSpeech(Bundle b) { }
    @Override public void onBeginningOfSpeech() { }
    @Override public void onRmsChanged(float v) { }
    @Override public void onBufferReceived(byte[] b) { }
    @Override public void onEndOfSpeech() { }
    @Override public void onEvent(int t, Bundle b) { }

    @Override public void onBackPressed() { moveTaskToBack(true); }
    @Override protected void onDestroy() {
        if (speech != null) speech.destroy();
        web.destroy();
        super.onDestroy();
    }

    /** Called from the page's JavaScript as window.Kadai */
    private class Bridge {
        private AtomicFile file() { return new AtomicFile(new File(getFilesDir(), "shop.json")); }

        @JavascriptInterface public synchronized String load() {
            try { return new String(file().readFully(), StandardCharsets.UTF_8); } catch (IOException e) { return ""; }
        }
        @JavascriptInterface public synchronized boolean save(String json) {
            AtomicFile f = file();
            FileOutputStream o = null;
            try {
                o = f.startWrite();
                o.write(json.getBytes(StandardCharsets.UTF_8));
                f.finishWrite(o);
                return true;
            } catch (IOException e) {
                if (o != null) f.failWrite(o);
                return false;
            }
        }
        @JavascriptInterface public void listen() { runOnUiThread(MainActivity.this::listen); }
        @JavascriptInterface public void stop() { runOnUiThread(() -> { if (speech != null) speech.stopListening(); }); }
        @JavascriptInterface public void copy(String t) {
            runOnUiThread(() -> ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("bill", t)));
        }
        @JavascriptInterface public void share(String t) {
            runOnUiThread(() -> open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null)));
        }
    }
}
