package fr.poele;

import android.app.Activity;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;

/**
 * L'appli : ouvre la page du poêle en plein écran (voir Navigateur) et relit l'état des widgets au passage.
 * Reste sous la page tant qu'elle est ouverte, et se ferme quand on en revient.
 */
public class MainActivity extends Activity {
    private Navigateur navigateur;
    private boolean ouverte;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved != null && saved.getBoolean("ouverte")) { finish(); return; }   // recréée au retour de la page
        if (saved == null && demanderNotifications()) return;   // la suite dans onRequestPermissionsResult
        if (saved != null && saved.getBoolean("question")) return;   // la question est encore affichée
        ouvrir();
    }

    /** Android 13+ : accord demandé une seule fois, AVANT Chrome, pour qu'il retrouve les notifications déjà activées. */
    private boolean demanderNotifications() {
        if (Build.VERSION.SDK_INT < 33 || Notifications.autorisees(this) || Notifications.dejaDemande(this)) return false;
        Notifications.demander(this);
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] reponses) {
        // Réponse vide : question interrompue (rotation…), Android la repose à l'activité recréée
        if (reponses.length > 0) Notifications.noterReponse(this);
        ouvrir();
    }

    private void ouvrir() {
        if (ouverte || isFinishing()) return;
        ouverte = true;
        navigateur = new Navigateur(this, adresse());
        navigateur.ouvrir();
        if (Poele.configure(this)) Poele.demanderRafraichissement(this);
    }

    /** Lien reçu (appui sur une notification, adresse de l'appli) s'il est bien dans l'appli, sinon la page d'accueil. */
    private Uri adresse() {
        String appli = Poele.appli(this);
        Uri u = getIntent().getData();
        if (u != null && u.toString().startsWith(appli)) return u;
        return Uri.parse(appli + (Poele.configure(this) ? "" : "?widgets=1"));   // pas encore relié : la page montre le bouton
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (ouverte) finish();
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("ouverte", ouverte);
        b.putBoolean("question", !ouverte);
    }

    @Override
    protected void onDestroy() {
        if (navigateur != null) navigateur.fermer();
        super.onDestroy();
    }
}
