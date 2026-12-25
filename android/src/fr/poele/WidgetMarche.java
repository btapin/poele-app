package fr.poele;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONObject;

/**
 * Marche/arrêt : affiche si le poêle chauffe. Un appui ouvre la confirmation « Allumer / Éteindre le poêle ? »
 * quand un jeton est saisi dans les réglages ; sans jeton, il ouvre l'appli (le widget reste en lecture seule).
 */
public class WidgetMarche extends WidgetBase {

    /** attente = texte pendant l'envoi d'une commande (« Allumage… »), ou null. */
    static void dessiner(Context ctx, AppWidgetManager mgr, int widget, String attente) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_marche);
        JSONObject j = Poele.etat(ctx);
        Boolean eteint = Poele.eteint(j);
        String alarme = Poele.alarme(j);

        String icone, statut;              // icone = emoji, ou null pour le symbole marche/arrêt
        int couleur = 0xFFF3ECE4, teinte = 0xFFB8AA9A;
        if (j == null) { icone = null; statut = Poele.configure(ctx) ? "Poêle" : "À configurer"; }
        else if (!alarme.isEmpty()) { icone = "⚠️"; statut = "Alarme"; couleur = WidgetEtat.ALARME; }
        else if (Boolean.FALSE.equals(eteint)) { icone = "🔥"; statut = "En marche"; couleur = WidgetEtat.FEU; }
        else if (Boolean.TRUE.equals(eteint)) { icone = null; statut = "Éteint"; couleur = teinte = WidgetEtat.FROID; }
        else { icone = null; statut = "Inconnu"; }

        boolean envoi = attente != null;
        v.setViewVisibility(R.id.attente, envoi ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.icone, !envoi && icone != null ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.symbole, !envoi && icone == null ? View.VISIBLE : View.GONE);
        if (icone != null) v.setTextViewText(R.id.icone, icone);
        v.setInt(R.id.symbole, "setColorFilter", teinte);
        v.setTextViewText(R.id.statut, envoi ? attente : statut);
        v.setTextColor(R.id.statut, envoi ? 0xFFF3ECE4 : couleur);

        PendingIntent pi;
        if (!Poele.configure(ctx) || Poele.jeton(ctx).isEmpty()) {
            pi = Poele.appuiOuvrir(ctx, 3);
            v.setContentDescription(R.id.racine, "Poêle " + statut + ". Ouvrir l'appli");
        } else {
            Intent i = new Intent(ctx, CommandeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            pi = PendingIntent.getActivity(ctx, 4, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            v.setContentDescription(R.id.racine, "Poêle " + statut + ". " + (Boolean.FALSE.equals(eteint) ? "Éteindre" : "Allumer"));
        }
        v.setOnClickPendingIntent(R.id.racine, pi);
        mgr.updateAppWidget(widget, v);
    }
}
