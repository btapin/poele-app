package fr.poele;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * Lien poele://config?r=…&j=…&q=… envoyé par le bouton « Activer les widgets Android » de la PWA :
 * enregistre l'adresse du relais, le jeton et le prénom (aucune saisie), puis lit l'état une première fois.
 * Le lien doit contenir l'adresse ET le jeton : une page tierce ne peut donc pas détourner le jeton déjà enregistré.
 */
public class LiaisonActivity extends Activity {
    private LinearLayout corps;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        corps = new LinearLayout(this);
        corps.setOrientation(LinearLayout.VERTICAL);
        corps.setPadding(dp(24), dp(20), dp(24), dp(12));
        setContentView(corps);

        Uri u = getIntent().getData();
        String r = u == null ? null : u.getQueryParameter("r");
        String j = u == null ? null : u.getQueryParameter("j");
        String q = u == null ? null : u.getQueryParameter("q");
        if (r == null || j == null || !r.trim().startsWith("https://") || j.trim().isEmpty()) {
            fin("Lien incomplet", "Ouvre la PWA du poêle, puis Réglages › « Activer les widgets Android ».");
            return;
        }
        Poele.prefs(this).edit()
                .putString("relais", r.trim().replaceAll("/+$", "")).putString("jeton", j.trim())
                .putString("prenom", q == null ? "" : q.trim()).putString("cle", "").remove("etat").apply();

        texte("Liaison avec le poêle…", 20);
        corps.addView(new ProgressBar(this));
        final android.content.Context app = getApplicationContext();
        new Thread(new Runnable() { public void run() {
            final String err = Poele.rafraichir(app);
            if (!Poele.aucunWidget(app)) Poele.programmer(app);
            runOnUiThread(new Runnable() { public void run() {
                if (isFinishing()) return;
                if (!err.isEmpty()) { fin("Pas encore relié", err); return; }
                JSONObject e = Poele.etat(app);
                Boolean et = Poele.eteint(e);
                String st = Boolean.FALSE.equals(et) ? "🔥 En marche" : Boolean.TRUE.equals(et) ? "❄️ Éteint" : "❔";
                fin("✓ Widgets reliés", "Poêle " + st + " · " + Poele.nombre(e, "temperatureC") + " °C\n\n"
                        + "Ajoute-les : appui long sur l'écran d'accueil › Widgets › Poêle.");
            } });
        } }).start();
    }

    private void fin(String titre, String detail) {
        corps.removeAllViews();
        texte(titre, 20);
        texte(detail, 15);
        Button ok = new Button(this, null, android.R.attr.borderlessButtonStyle);
        ok.setText("OK");
        ok.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        LinearLayout l = new LinearLayout(this);
        l.setGravity(android.view.Gravity.END);
        l.addView(ok);
        corps.addView(l);
    }

    private void texte(String t, int sp) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setPadding(0, 0, 0, dp(8));
        corps.addView(v);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
