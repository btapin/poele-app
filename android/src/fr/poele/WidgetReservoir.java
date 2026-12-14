package fr.poele;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.RemoteViews;

import org.json.JSONObject;

/** Jauge du réservoir du salon : niveau estimé par le relais (même calcul que la jauge de l'appli). */
public class WidgetReservoir extends WidgetBase {

    /** Couleurs de la jauge de l'appli (granules.js, couleurReservoir). */
    static int couleur(int pct) {
        if (pct < 0) return 0xFF5D6178;
        return pct > 50 ? 0xFF3FD29A : pct > 25 ? 0xFFF2D14B : pct > 10 ? 0xFFF0932B : 0xFFE04848;
    }

    static void dessiner(Context ctx, AppWidgetManager mgr, int widget) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_reservoir);
        JSONObject j = Poele.etat(ctx);
        JSONObject r = j == null ? null : j.optJSONObject("reservoir");
        int pct = r == null || r.isNull("pourcent") ? -1 : r.optInt("pourcent", -1);
        double depasse = r == null ? 0 : r.optDouble("depasseH", 0);

        String detail;
        if (j == null) detail = Poele.configure(ctx) ? (Poele.erreur(ctx).isEmpty() ? "Lecture…" : Poele.erreur(ctx)) : "À configurer";
        else if (r == null) detail = "Niveau inconnu";
        else if (r.optBoolean("coupe")) detail = "⛔ Poêle coupé : à remplir";
        else if (depasse > 0) detail = "Dépassé de " + Poele.duree(depasse);
        else if (r.isNull("restantH")) detail = r.isNull("rempliLe") ? "Jamais rempli" : "Autonomie en apprentissage";
        else detail = "≈ " + Poele.duree(r.optDouble("restantH", 0)) + " de chauffe";

        v.setTextViewText(R.id.pourcent, pct < 0 || depasse > 0 ? "? %" : pct + " %");
        v.setTextColor(R.id.pourcent, pct < 0 ? 0xFFF3ECE4 : couleur(pct));
        v.setTextViewText(R.id.detail, detail);
        v.setImageViewBitmap(R.id.cuve, cuve(ctx, depasse > 0 ? 6 : pct));
        v.setContentDescription(R.id.racine, "Réservoir " + (pct < 0 ? "inconnu" : pct + " pour cent") + ", " + detail + ". Ouvrir l'appli");
        v.setOnClickPendingIntent(R.id.racine, Poele.appuiOuvrir(ctx, 2));
        mgr.updateAppWidget(widget, v);
    }

    /** Petite cuve dessinée : contour clair, remplie par le bas à pct % (vide et grise si inconnu). */
    static Bitmap cuve(Context ctx, int pct) {
        float d = ctx.getResources().getDisplayMetrics().density;
        int w = Math.round(28 * d), h = Math.round(44 * d);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float t = 2 * d, rayon = 6 * d;
        RectF ext = new RectF(t / 2, t / 2, w - t / 2, h - t / 2);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(ext, rayon, rayon, p);
        if (pct > 0) {
            RectF in = new RectF(ext.left + t, ext.top + t, ext.right - t, ext.bottom - t);
            float haut = in.bottom - in.height() * Math.min(100, pct) / 100f;
            c.save();
            c.clipRect(in.left, haut, in.right, in.bottom);
            p.setColor(couleur(pct));
            c.drawRoundRect(in, rayon - t, rayon - t, p);
            c.restore();
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(t);
        p.setColor(0xFFB8AA9A);
        c.drawRoundRect(ext, rayon, rayon, p);
        return b;
    }
}
