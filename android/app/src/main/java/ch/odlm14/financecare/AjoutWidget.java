package ch.odlm14.financecare;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

public class AjoutWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        Widgets.mettreAJour(ctx, mgr, ids, Widgets.AJOUT);
    }
}
