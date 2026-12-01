package ch.odlm14.financecare;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

/** Affichage des 4 widgets à partir du dernier résumé envoyé par l'application. */
public final class Widgets {
    private static final String PREFS = "fc_widgets";
    private static final String CLE = "resume";

    static final int SOLDE = 0, AJOUT = 1, BUDGET = 2, AVENIR = 3;
    private static final Class<?>[] FOURNISSEURS = { SoldeWidget.class, AjoutWidget.class, BudgetWidget.class, AVenirWidget.class };

    private Widgets() { }

    /** Enregistre le résumé et redessine tous les widgets posés sur l'écran d'accueil. */
    static void enregistrer(Context ctx, String json) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CLE, json).apply();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int k = 0; k < FOURNISSEURS.length; k++) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, FOURNISSEURS[k]));
            if (ids.length > 0) mettreAJour(ctx, mgr, ids, k);
        }
    }

    static JSONObject resume(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try { return new JSONObject(p.getString(CLE, "{\"empty\":true}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    static void mettreAJour(Context ctx, AppWidgetManager mgr, int[] ids, int type) {
        JSONObject d = resume(ctx);
        for (int id : ids) {
            RemoteViews v;
            switch (type) {
                case SOLDE: v = solde(ctx, d); break;
                case AJOUT: v = ajout(ctx); break;
                case BUDGET: v = budget(ctx, d); break;
                default: v = avenir(ctx, d); break;
            }
            mgr.updateAppWidget(id, v);
        }
    }

    /* ---------- ouverture de l'application ---------- */
    private static PendingIntent ouvrir(Context ctx, String action, int code) {
        Intent i = new Intent(ctx, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (action != null) i.putExtra(MainActivity.EXTRA_ACTION, action);
        i.setAction("fc." + (action == null ? "ouvrir" : action));
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static boolean vide(JSONObject d) { return d.optBoolean("empty", false) || !d.has("total"); }

    private static int couleur(String c, int defaut) {
        try { return Color.parseColor(c); } catch (Exception e) { return defaut; }
    }

    private static int id(Context ctx, String nom) {
        return ctx.getResources().getIdentifier(nom, "id", ctx.getPackageName());
    }

    private static void heure(RemoteViews v, JSONObject d) {
        v.setTextViewText(R.id.heure, d.optString("updated", ""));
    }

    /* ---------- Solde des comptes ---------- */
    static RemoteViews solde(Context ctx, JSONObject d) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_solde);
        v.setOnClickPendingIntent(R.id.racine, ouvrir(ctx, null, 10));
        boolean rien = vide(d);
        v.setViewVisibility(R.id.vide, rien ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.total, rien ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.sous, rien ? View.GONE : View.VISIBLE);
        heure(v, d);
        v.setTextViewText(R.id.total, d.optString("total", ""));
        v.setTextViewText(R.id.sous, d.optString("nAccounts", ""));
        JSONArray a = d.optJSONArray("accounts");
        for (int i = 1; i <= 4; i++) {
            JSONObject x = a == null ? null : a.optJSONObject(i - 1);
            v.setViewVisibility(id(ctx, "l" + i), x == null || rien ? View.GONE : View.VISIBLE);
            if (x == null) continue;
            v.setTextColor(id(ctx, "lpoint" + i), couleur(x.optString("c"), 0xFF1B64BE));
            v.setTextViewText(id(ctx, "lnom" + i), x.optString("n"));
            v.setTextViewText(id(ctx, "lval" + i), x.optString("b"));
        }
        return v;
    }

    /* ---------- Ajout rapide ---------- */
    static RemoteViews ajout(Context ctx) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_ajout);
        v.setOnClickPendingIntent(R.id.racine, ouvrir(ctx, null, 20));
        v.setOnClickPendingIntent(R.id.b_transfert, ouvrir(ctx, "add-transfer", 21));
        v.setOnClickPendingIntent(R.id.b_depense, ouvrir(ctx, "add-expense", 22));
        v.setOnClickPendingIntent(R.id.b_revenu, ouvrir(ctx, "add-income", 23));
        return v;
    }

    /* ---------- Budget du mois ---------- */
    static RemoteViews budget(Context ctx, JSONObject d) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_budget);
        v.setOnClickPendingIntent(R.id.racine, ouvrir(ctx, null, 30));
        boolean rien = vide(d);
        JSONObject b = d.optJSONObject("budget");
        if (b == null) b = new JSONObject();
        heure(v, d);
        v.setViewVisibility(R.id.vide, rien ? View.VISIBLE : View.GONE);
        v.setTextViewText(R.id.titre, b.optString("title", "Budget du mois"));
        v.setTextViewText(R.id.reste, rien ? "" : b.optString("remaining", "—"));
        v.setTextViewText(R.id.sur, rien ? "" : b.optString("of", ""));
        String st = b.optString("status", "ok");
        int pct = b.optInt("pct", 0);
        int[] barres = { R.id.barre_vert, R.id.barre_orange, R.id.barre_rouge };
        int choisie = "over".equals(st) ? 2 : "warn".equals(st) ? 1 : 0;
        for (int k = 0; k < 3; k++) {
            boolean on = k == choisie && !rien && b.optBoolean("has", false);
            v.setViewVisibility(barres[k], on ? View.VISIBLE : View.GONE);
            if (on) v.setProgressBar(barres[k], 100, pct, false);
        }
        JSONArray c = b.optJSONArray("cats");
        for (int i = 1; i <= 2; i++) {
            JSONObject x = c == null ? null : c.optJSONObject(i - 1);
            v.setViewVisibility(id(ctx, "c" + i), x == null || rien ? View.GONE : View.VISIBLE);
            if (x == null) continue;
            v.setTextColor(id(ctx, "cpoint" + i), couleur(x.optString("c"), 0xFF1B64BE));
            v.setTextViewText(id(ctx, "cnom" + i), x.optString("n"));
            v.setTextViewText(id(ctx, "cval" + i), x.optString("t"));
        }
        return v;
    }

    /* ---------- À venir et transferts ---------- */
    static RemoteViews avenir(Context ctx, JSONObject d) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_avenir);
        v.setOnClickPendingIntent(R.id.racine, ouvrir(ctx, null, 40));
        boolean rien = vide(d);
        heure(v, d);
        JSONArray a = d.optJSONArray("upcoming");
        boolean aucun = a == null || a.length() == 0;
        v.setViewVisibility(R.id.vide, rien || aucun ? View.VISIBLE : View.GONE);
        if (!rien && aucun) v.setTextViewText(R.id.vide, "Rien à venir ce mois-ci");
        for (int i = 1; i <= 4; i++) {
            JSONObject x = a == null || rien ? null : a.optJSONObject(i - 1);
            v.setViewVisibility(id(ctx, "l" + i), x == null ? View.GONE : View.VISIBLE);
            if (x == null) continue;
            boolean transfert = "t".equals(x.optString("k"));
            v.setTextViewText(id(ctx, "lnom" + i), x.optString("t"));
            v.setTextColor(id(ctx, "lnom" + i), transfert ? 0xFF6A4CE2 : 0xFF141A24);
            v.setTextViewText(id(ctx, "lval" + i), x.optString("a"));
        }
        return v;
    }
}
