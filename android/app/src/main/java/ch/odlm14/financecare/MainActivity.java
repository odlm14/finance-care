package ch.odlm14.financecare;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

/**
 * Finance_Care pour Android : affiche la version mobile (la même que sur GitHub Pages) et alimente les widgets.
 * La connexion à Dropbox, la synchronisation et le fonctionnement hors ligne restent ceux de la version mobile.
 */
public class MainActivity extends Activity {
    public static final String EXTRA_ACTION = "fc_action";

    private WebView web;
    private boolean pageReady = false;
    private String pendingAction = null;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(s.getUserAgentString() + " FinanceCareAndroid/" + BuildConfig.VERSION_NAME);

        web.addJavascriptInterface(new Pont(), "FinanceCareAndroid");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (resteDansLApp(u)) return false;
                // Autres sites : ouverts dans le navigateur du téléphone
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageReady = true;
                envoyerAction();
            }
        });

        pendingAction = actionDe(getIntent());
        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl(BuildConfig.APP_URL);
    }

    /** Pages de Finance_Care et connexion Dropbox : dans l'application. */
    private static boolean resteDansLApp(Uri u) {
        String host = u.getHost() == null ? "" : u.getHost();
        Uri app = Uri.parse(BuildConfig.APP_URL);
        if (host.equals(app.getHost())) return true;
        return host.equals("dropbox.com") || host.endsWith(".dropbox.com")
            || host.equals("login.microsoftonline.com") || host.equals("login.live.com");
    }

    private static String actionDe(Intent i) {
        return i == null ? null : i.getStringExtra(EXTRA_ACTION);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String a = actionDe(intent);
        if (a != null) { pendingAction = a; envoyerAction(); }
    }

    /** Bouton d'un widget : ouvre le bon formulaire (Transfert, Dépense, Revenu). */
    private void envoyerAction() {
        if (!pageReady || pendingAction == null) return;
        String a = JSONObject.quote(pendingAction);
        pendingAction = null;
        web.evaluateJavascript("window.FC_PENDING=" + a + ";window.FC_RUN&&window.FC_RUN();", null);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.evaluateJavascript("window.dispatchEvent(new Event('pagehide'));", null);
    }

    /** Objet visible depuis la page : reçoit le résumé pour les widgets. */
    private class Pont {
        @JavascriptInterface
        public void updateWidgets(String json) {
            Widgets.enregistrer(getApplicationContext(), json);
        }
    }
}
