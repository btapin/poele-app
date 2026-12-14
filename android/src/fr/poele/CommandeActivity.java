package fr.poele;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** « Allumer le poêle ? » / « Éteindre le poêle ? » : confirmation avant POST /commande (évite un appui par mégarde). */
public class CommandeActivity extends Activity {
    private LinearLayout corps;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        JSONObject j = Poele.etat(this);
        Boolean eteint = Poele.eteint(j);
        String alarme = Poele.alarme(j);

        corps = new LinearLayout(this);
        corps.setOrientation(LinearLayout.VERTICAL);
        corps.setPadding(dp(24), dp(20), dp(24), dp(12));
        setContentView(corps);

        String etat = "Température " + Poele.nombre(j, "temperatureC") + " °C · consigne " + Poele.nombre(j, "consigneC") + " °C";
        if (!alarme.isEmpty()) {
            titre("Poêle en alarme");
            texte(alarme + "\nIl doit être réarmé directement sur le poêle.");
            boutons(new String[]{"Ouvrir l'appli", "Fermer"}, new Runnable[]{ouvrir(), fermer()});
        } else if (eteint == null) {
            titre("Allumer ou éteindre ?");
            texte("L'état du poêle n'est pas connu pour l'instant.\n" + etat);
            boutons(new String[]{"Éteindre", "Allumer", "Annuler"}, new Runnable[]{envoyer(false), envoyer(true), fermer()});
        } else {
            boolean allumer = eteint;
            titre(allumer ? "Allumer le poêle ?" : "Éteindre le poêle ?");
            texte((allumer ? "Il est éteint. " : "Il est en marche. ") + etat);
            boutons(new String[]{"Annuler", allumer ? "Allumer" : "Éteindre"}, new Runnable[]{fermer(), envoyer(allumer)});
        }
    }

    private Runnable envoyer(final boolean allumer) {
        return new Runnable() { public void run() {
            corps.removeAllViews();
            titre(allumer ? "Allumage en cours…" : "Extinction en cours…");
            ProgressBar roue = new ProgressBar(CommandeActivity.this);
            corps.addView(roue);
            setFinishOnTouchOutside(false);
            final AppWidgetManager mgr = AppWidgetManager.getInstance(CommandeActivity.this);
            for (int id : Poele.ids(CommandeActivity.this, WidgetMarche.class)) {
                WidgetMarche.dessiner(CommandeActivity.this, mgr, id, allumer ? "Allumage…" : "Extinction…");
            }
            final android.content.Context app = getApplicationContext();
            new Thread(new Runnable() { public void run() {
                final String err = Poele.commander(app, allumer);
                Poele.dessinerTout(app);
                runOnUiThread(new Runnable() { public void run() {
                    if (err.isEmpty()) {
                        Toast.makeText(app, allumer ? "🔥 Poêle allumé" : "Poêle éteint", Toast.LENGTH_SHORT).show();
                        finish();
                    } else if (!isFinishing()) {
                        corps.removeAllViews();
                        titre("Commande non envoyée");
                        texte(err);
                        boutons(new String[]{"Ouvrir l'appli", "Fermer"}, new Runnable[]{ouvrir(), fermer()});
                        setFinishOnTouchOutside(true);
                    }
                } });
            } }).start();
        } };
    }

    private Runnable fermer() { return new Runnable() { public void run() { finish(); } }; }
    private Runnable ouvrir() { return new Runnable() { public void run() { Poele.ouvrirAppli(CommandeActivity.this); finish(); } }; }

    private void titre(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        v.setPadding(0, 0, 0, dp(8));
        corps.addView(v);
    }

    private void texte(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        corps.addView(v);
    }

    private void boutons(String[] noms, final Runnable[] actions) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(android.view.Gravity.END);
        l.setPadding(0, dp(12), 0, 0);
        for (int k = 0; k < noms.length; k++) {
            Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
            b.setText(noms[k]);
            final Runnable a = actions[k];
            b.setOnClickListener(new View.OnClickListener() { public void onClick(View x) { a.run(); } });
            l.addView(b);
        }
        corps.addView(l);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
