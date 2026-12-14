package fr.poele;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Réglages des widgets : adresse du relais et clé du widget (les mêmes que pour KWGT), adresse de la PWA,
 * et, facultatif, le jeton GitHub de l'appli pour que le widget Marche/arrêt pilote le poêle.
 * S'ouvre aussi à la pose d'un widget (avant Android 12) et par appui long sur un widget › Réglages.
 */
public class ReglagesActivity extends Activity {
    private EditText relais, cle, appli, jeton, prenom;
    private TextView resultat;
    private int widget = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Bundle x = getIntent().getExtras();
        if (x != null) widget = x.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (widget != AppWidgetManager.INVALID_APPWIDGET_ID) {
            // Le widget se pose même si on ferme sans rien changer
            setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget));
        }
        setTitle("Réglages des widgets");

        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(20), dp(16), dp(20), dp(24));
        ScrollView s = new ScrollView(this);
        s.addView(c);
        setContentView(s);

        titre(c, "Widgets du poêle");
        note(c, "Le plus simple : dans la PWA du poêle, Réglages › « Activer les widgets Android ». Rien à saisir ici.");
        Button pwa = new Button(this);
        pwa.setText("Ouvrir la PWA pour relier les widgets");
        pwa.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { Poele.ouvrirAppli(ReglagesActivity.this, "?widgets=1"); } });
        c.addView(pwa, new LinearLayout.LayoutParams(-1, -2));
        titre(c, "Réglage manuel (facultatif)");
        note(c, "Les widgets lisent le relais Cloudflare avec la même clé que KWGT. Tu peux coller ici l'adresse complète "
                + "du widget KWGT (…/widget?cle=…) : l'adresse et la clé seront séparées toutes seules.");
        relais = champ(c, "Adresse du relais", "https://poele.xxxx.workers.dev", Poele.relais(this), InputType.TYPE_TEXT_VARIATION_URI);
        cle = champ(c, "Clé du widget", "", Poele.cle(this), InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        appli = champ(c, "Adresse de l'appli (PWA)", Poele.APPLI_DEFAUT, Poele.prefs(this).getString("appli", ""), InputType.TYPE_TEXT_VARIATION_URI);

        titre(c, "Marche / arrêt (facultatif)");
        note(c, "Sans jeton, un appui sur le widget Marche/arrêt ouvre l'appli. Avec le jeton GitHub de l'appli du poêle, "
                + "il propose d'allumer ou d'éteindre (avec confirmation). Le jeton reste sur ce téléphone.");
        jeton = champ(c, "Jeton d'accès GitHub", "github_pat_…", Poele.jeton(this), InputType.TYPE_TEXT_VARIATION_PASSWORD);
        prenom = champ(c, "Prénom (pour l'historique)", "", Poele.prenom(this), InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        Button ok = new Button(this);
        ok.setText("Enregistrer et tester");
        ok.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { enregistrer(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(16);
        c.addView(ok, lp);

        resultat = new TextView(this);
        resultat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        resultat.setPadding(0, dp(12), 0, 0);
        c.addView(resultat);

        note(c, "Ajouter un widget : appui long sur l'écran d'accueil › Widgets › Poêle. Version " + BuildInfo.VERSION + ".");
    }

    private void enregistrer() {
        String r = relais.getText().toString().trim(), k = cle.getText().toString().trim();
        // Adresse KWGT collée en entier (dans l'un ou l'autre champ) : https://…/widget?cle=XXX&format=kwgt&t=…
        // La clé de l'adresse l'emporte toujours ; l'adresse du relais est réduite à https://hôte.
        for (String t : new String[]{k, r}) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("[?&]cle=([^&#\\s]+)").matcher(t);
            if (m.find()) {
                k = Uri.decode(m.group(1)).trim();
                java.util.regex.Matcher h = java.util.regex.Pattern.compile("https?://[^/?#\\s]+").matcher(t);
                if (h.find()) r = h.group();
                break;
            }
        }
        java.util.regex.Matcher h = java.util.regex.Pattern.compile("^(https?://)?[^/?#\\s]+").matcher(r);
        if (h.find()) r = h.group();          // « …workers.dev/widget » ou « …/ » : on garde l'hôte
        // Caractères invisibles ou parasites du copier-coller (espaces insécables, largeur nulle, guillemets, `…`)
        k = k.replaceAll("[^A-Za-z0-9_\\-]", "");
        r = r.replaceAll("[\\s\\u00A0\\u200B-\\u200D\\u2060\\uFEFF`'\"<>]", "");
        r = r.replaceAll("/+$", "");
        if (!r.isEmpty() && !r.startsWith("http")) r = "https://" + r;
        relais.setText(r);
        cle.setText(k);
        String a = appli.getText().toString().trim();
        Poele.prefs(this).edit()
                .putString("relais", r).putString("cle", k).putString("appli", a)
                .putString("jeton", jeton.getText().toString().trim()).putString("prenom", prenom.getText().toString().trim())
                .remove("etat").apply();
        resultat.setText("Test du relais…");
        final android.content.Context app = getApplicationContext();
        new Thread(new Runnable() { public void run() {
            final String err = Poele.rafraichir(app);
            if (!Poele.aucunWidget(app)) Poele.programmer(app);
            runOnUiThread(new Runnable() { public void run() {
                if (!err.isEmpty()) { resultat.setText("✗ " + err); return; }
                org.json.JSONObject j = Poele.etat(app);
                Boolean e = Poele.eteint(j);
                String st = !Poele.alarme(j).isEmpty() ? "⚠️ " + Poele.alarme(j) : Boolean.FALSE.equals(e) ? "🔥 En marche" : Boolean.TRUE.equals(e) ? "❄️ Éteint" : "❔";
                resultat.setText("✓ Relais joint : " + st + " · " + Poele.nombre(j, "temperatureC") + " °C"
                        + (j != null && j.optJSONObject("reservoir") != null ? "" : "\nLe niveau du réservoir n'est pas encore fourni par le relais."));
            } });
        } }).start();
    }

    private void titre(LinearLayout c, String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        v.setPadding(0, dp(16), 0, dp(4));
        c.addView(v);
    }

    private void note(LinearLayout c, String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        v.setAlpha(0.75f);
        v.setPadding(0, dp(4), 0, dp(4));
        c.addView(v);
    }

    private EditText champ(LinearLayout c, String libelle, String exemple, String valeur, int type) {
        TextView l = new TextView(this);
        l.setText(libelle);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        l.setPadding(0, dp(10), 0, 0);
        c.addView(l);
        EditText e = new EditText(this);
        e.setHint(exemple);
        e.setText(valeur);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | type);
        c.addView(e);
        return e;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
