package fr.poele;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.widget.RemoteViews;

import org.json.JSONObject;

/** État du poêle : 🔥/❄️/⚠️, température du salon, consigne, et l'heure du relevé quand il date (ou hors ligne). */
public class WidgetEtat extends WidgetBase {
    static final int FEU = 0xFFFF7A2F, FROID = 0xFFA8C8FF, ALARME = 0xFFFF6B6B, DOUX = 0xFFB8AA9A;

    static void dessiner(Context ctx, AppWidgetManager mgr, int widget) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_etat);
        JSONObject j = Poele.etat(ctx);
        String err = Poele.erreur(ctx);
        Boolean eteint = Poele.eteint(j);
        String alarme = Poele.alarme(j);

        String icone, statut;
        int couleur;
        if (j == null) { icone = "🔥"; statut = Poele.configure(ctx) ? "Lecture…" : "À configurer"; couleur = DOUX; }
        else if (!alarme.isEmpty()) { icone = "⚠️"; statut = alarme; couleur = ALARME; }
        else if (Boolean.FALSE.equals(eteint)) { icone = "🔥"; statut = "En marche"; couleur = FEU; }
        else if (Boolean.TRUE.equals(eteint)) { icone = "❄️"; statut = "Éteint"; couleur = FROID; }
        else { icone = "❔"; statut = "Inconnu"; couleur = DOUX; }

        v.setTextViewText(R.id.icone, icone);
        v.setTextViewText(R.id.statut, statut);
        v.setTextColor(R.id.statut, couleur);
        v.setTextViewText(R.id.temperature, Poele.nombre(j, "temperatureC") + " °C");

        StringBuilder d = new StringBuilder("Consigne ").append(Poele.nombre(j, "consigneC")).append(" °C");
        long releve = j == null ? 0 : j.optLong("horodatage", 0);
        if (j != null && releve > 0 && (!err.isEmpty() || System.currentTimeMillis() - releve > Poele.VIEUX_MS)) {
            d.append(" · relevé ").append(Poele.heure(releve));
        }
        if (j == null && !err.isEmpty()) d = new StringBuilder(err);
        v.setTextViewText(R.id.detail, d);
        v.setContentDescription(R.id.racine, "Poêle " + statut + ", " + Poele.nombre(j, "temperatureC") + " degrés. Ouvrir l'appli");
        v.setOnClickPendingIntent(R.id.racine, Poele.appuiOuvrir(ctx, 1));
        mgr.updateAppWidget(widget, v);
    }
}
