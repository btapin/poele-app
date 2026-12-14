package fr.poele;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.SystemClock;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Ce que partagent les widgets : réglages, dernier état reçu du relais (GET /widget?format=json, lecture seule),
 * ouverture de la PWA et commande marche/arrêt (POST /commande avec le jeton GitHub, seulement s'il est saisi).
 */
final class Poele {
    static final String APPLI_DEFAUT = "https://btapin.github.io/poele-app/";
    static final long VIEUX_MS = 10 * 60 * 1000;        // au-delà, le widget d'état affiche l'heure du relevé

    private Poele() { }

    // ------------------------------------------------------------------ réglages

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("poele", Context.MODE_PRIVATE);
    }

    static String relais(Context ctx) { return prefs(ctx).getString("relais", ""); }
    static String cle(Context ctx) { return prefs(ctx).getString("cle", "").replaceAll("[^A-Za-z0-9_\\-]", ""); }
    static String jeton(Context ctx) { return prefs(ctx).getString("jeton", ""); }
    static String prenom(Context ctx) { return prefs(ctx).getString("prenom", ""); }
    static String appli(Context ctx) {
        String a = prefs(ctx).getString("appli", "");
        return a.isEmpty() ? APPLI_DEFAUT : a;
    }

    static boolean configure(Context ctx) {
        return !relais(ctx).isEmpty() && (!cle(ctx).isEmpty() || !jeton(ctx).isEmpty());
    }

    // ------------------------------------------------------------------ dernier état connu

    /** Dernier état reçu (JSON du relais), ou null. */
    static JSONObject etat(Context ctx) {
        try {
            String s = prefs(ctx).getString("etat", "");
            return s.isEmpty() ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    /** Message d'erreur du dernier rafraîchissement raté, ou "" s'il a réussi. */
    static String erreur(Context ctx) { return prefs(ctx).getString("erreur", ""); }

    static void enregistrerEtat(Context ctx, JSONObject etat) {
        prefs(ctx).edit().putString("etat", etat.toString()).putString("erreur", "").apply();
    }

    // ------------------------------------------------------------------ réseau

    static final class Reponse {
        final int code;
        final String corps;
        Reponse(int code, String corps) { this.code = code; this.corps = corps; }
        JSONObject json() { try { return new JSONObject(corps); } catch (Exception e) { return new JSONObject(); } }
    }

    static Reponse appeler(String methode, String adresse, String jeton, String corps, int delaiMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(adresse).openConnection();
        try {
            c.setRequestMethod(methode);
            c.setConnectTimeout(8000);
            c.setReadTimeout(delaiMs);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("User-Agent", "PoeleAndroid/" + BuildInfo.VERSION);
            if (jeton != null) c.setRequestProperty("Authorization", "Bearer " + jeton);
            if (corps != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                OutputStream o = c.getOutputStream();
                o.write(corps.getBytes("UTF-8"));
                o.close();
            }
            int code = c.getResponseCode();
            InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            if (in != null) {
                byte[] t = new byte[8192];
                for (int n; (n = in.read(t)) > 0; ) b.write(t, 0, n);
                in.close();
            }
            return new Reponse(code, b.toString("UTF-8"));
        } finally {
            c.disconnect();
        }
    }

    /** Lit l'état sur le relais (hors du fil principal), l'enregistre et redessine les widgets. Renvoie "" ou l'erreur. */
    static String rafraichir(Context ctx) {
        String err;
        if (!configure(ctx)) {
            err = "À configurer";
        } else {
            try {
                // Relié depuis la PWA : le jeton GitHub suffit (lecture seule) ; sinon la clé du widget (KWGT)
                String k = cle(ctx);
                Reponse r = k.isEmpty()
                        ? appeler("GET", relais(ctx) + "/widget?format=json", jeton(ctx), null, 25000)
                        : appeler("GET", relais(ctx) + "/widget?cle=" + URLEncoder.encode(k, "UTF-8") + "&format=json", null, null, 25000);
                if (r.code == 200) {
                    JSONObject j = r.json();
                    j.put("recuLe", System.currentTimeMillis());
                    enregistrerEtat(ctx, j);
                    err = "";
                } else if (r.code == 401) {
                    err = "Accès refusé par le relais : dans la PWA, Réglages › « Activer les widgets Android »";
                }
                else err = "Relais : erreur " + r.code;
            } catch (Exception e) {
                err = "Pas de réseau";
            }
        }
        if (!err.isEmpty()) prefs(ctx).edit().putString("erreur", err).apply();
        dessinerTout(ctx);
        return err;
    }

    /** POST /commande {action:"on"|"off"} avec le jeton GitHub. Renvoie "" si le poêle a accepté, sinon le message d'erreur. */
    static String commander(Context ctx, boolean allumer) {
        try {
            JSONObject corps = new JSONObject().put("action", allumer ? "on" : "off").put("qui", prenom(ctx));
            Reponse r = appeler("POST", relais(ctx) + "/commande", jeton(ctx), corps.toString(), 60000);
            JSONObject j = r.json();
            if (r.code == 401) return "Jeton refusé par le relais (expiré ?)";
            if (r.code != 200 || !j.optBoolean("ok")) return j.optString("erreur", "Erreur " + r.code);
            JSONObject e = j.optJSONObject("etat");
            JSONObject ancien = etat(ctx);
            if (e != null) {
                JSONObject n = ancien != null ? ancien : new JSONObject();
                n.put("eteint", e.has("eteint") && !e.isNull("eteint") ? e.getBoolean("eteint") : JSONObject.NULL);
                n.put("alarme", e.optJSONObject("alarme") != null ? e.getJSONObject("alarme").optString("texte") : JSONObject.NULL);
                if (e.has("temperature")) n.put("temperatureC", e.get("temperature"));
                if (e.has("consigne")) n.put("consigneC", e.get("consigne"));
                n.put("horodatage", System.currentTimeMillis());
                n.put("recuLe", System.currentTimeMillis());
                enregistrerEtat(ctx, n);
            }
            return "";
        } catch (Exception e) {
            return "Pas de réseau : le poêle n'a pas reçu la commande";
        }
    }

    // ------------------------------------------------------------------ widgets

    static void dessinerTout(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int id : ids(ctx, WidgetEtat.class)) WidgetEtat.dessiner(ctx, mgr, id);
        for (int id : ids(ctx, WidgetReservoir.class)) WidgetReservoir.dessiner(ctx, mgr, id);
        for (int id : ids(ctx, WidgetMarche.class)) WidgetMarche.dessiner(ctx, mgr, id, null);
    }

    static int[] ids(Context ctx, Class<?> c) {
        return AppWidgetManager.getInstance(ctx).getAppWidgetIds(new ComponentName(ctx, c));
    }

    static boolean aucunWidget(Context ctx) {
        return ids(ctx, WidgetEtat.class).length + ids(ctx, WidgetReservoir.class).length + ids(ctx, WidgetMarche.class).length == 0;
    }

    /** Appui sur un widget d'état : ouvre la PWA (ou les réglages si rien n'est configuré). */
    static PendingIntent appuiOuvrir(Context ctx, int code) {
        Intent i = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Rafraîchissement régulier tant qu'il reste un widget (alarme inexacte : regroupée avec les autres réveils). */
    static void programmer(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_FIFTEEN_MINUTES,
                AlarmManager.INTERVAL_FIFTEEN_MINUTES, alarme(ctx));
    }

    static void deprogrammer(Context ctx) {
        ((AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE)).cancel(alarme(ctx));
    }

    private static PendingIntent alarme(Context ctx) {
        return PendingIntent.getBroadcast(ctx, 0, new Intent(ctx, Rafraichir.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void demanderRafraichissement(Context ctx) {
        ctx.sendBroadcast(new Intent(ctx, Rafraichir.class));
    }

    // ------------------------------------------------------------------ PWA

    /** Ouvre la PWA installée par Chrome (WebAPK) si on la trouve, sinon l'adresse dans le navigateur. */
    static void ouvrirAppli(Context ctx) { ouvrirAppli(ctx, ""); }

    /** suffixe : ajouté à l'adresse, par exemple "?widgets=1" pour montrer le bouton de liaison. */
    static void ouvrirAppli(Context ctx, String suffixe) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(appli(ctx) + suffixe)).addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            List<ResolveInfo> l = ctx.getPackageManager().queryIntentActivities(i, PackageManager.MATCH_ALL);
            for (ResolveInfo r : l) {
                if (r.activityInfo != null && r.activityInfo.packageName.startsWith("org.chromium.webapk")) {
                    i.setClassName(r.activityInfo.packageName, r.activityInfo.name);
                    break;
                }
            }
        } catch (RuntimeException ignore) { }
        try {
            ctx.startActivity(i);
        } catch (RuntimeException e) {
            i.setComponent(null);
            try { ctx.startActivity(i); } catch (RuntimeException ignore) { }
        }
    }

    // ------------------------------------------------------------------ mise en forme

    /** 21.5 -> "21,5" ; 21 -> "21" ; absent -> "--". */
    static String nombre(JSONObject j, String cle) {
        if (j == null || !j.has(cle) || j.isNull(cle)) return "--";
        double v = j.optDouble(cle, Double.NaN);
        if (Double.isNaN(v)) return "--";
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format(Locale.FRANCE, "%.1f", v);
    }

    /** 1734200000000 -> "20h15" (heure du téléphone). */
    static String heure(long ms) {
        return new SimpleDateFormat("HH'h'mm", Locale.FRANCE).format(new Date(ms));
    }

    /** 5.5 -> "5 h 30" ; 0.4 -> "24 min". */
    static String duree(double heures) {
        long min = Math.round(heures * 60);
        if (min < 60) return min + " min";
        long h = min / 60, m = min % 60;
        return m == 0 ? h + " h" : h + " h " + (m < 10 ? "0" : "") + m;
    }

    /** true = éteint, false = en marche, null = inconnu. */
    static Boolean eteint(JSONObject j) {
        if (j == null || !j.has("eteint") || j.isNull("eteint")) return null;
        return j.optBoolean("eteint");
    }

    static String alarme(JSONObject j) {
        return j == null || j.isNull("alarme") ? "" : j.optString("alarme", "");
    }
}
