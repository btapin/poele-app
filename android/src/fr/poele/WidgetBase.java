package fr.poele;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** Commun aux trois widgets : dessin depuis le dernier état connu, puis lecture du relais en arrière-plan. */
abstract class WidgetBase extends AppWidgetProvider {
    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        Poele.dessinerTout(ctx);
        Poele.programmer(ctx);
        org.json.JSONObject j = Poele.etat(ctx);   // plusieurs widgets posés en même temps : une seule lecture
        if (j != null && Poele.erreur(ctx).isEmpty() && System.currentTimeMillis() - j.optLong("recuLe", 0) < 60000) return;
        final Context app = ctx.getApplicationContext();
        final PendingResult fin = goAsync();
        new Thread(new Runnable() { public void run() {
            try { Poele.rafraichir(app); } finally { fin.finish(); }
        } }).start();
    }

    @Override
    public void onDisabled(Context ctx) {
        if (Poele.aucunWidget(ctx)) Poele.deprogrammer(ctx);
    }
}
