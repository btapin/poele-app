package fr.poele;

import android.app.Activity;
import android.os.Bundle;

/** Icône de l'appli et appui sur un widget d'état : ouvre la PWA (et relit l'état au passage). */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (!Poele.configure(this)) {
            Poele.ouvrirAppli(this, "?widgets=1");   // la PWA montre « Activer les widgets Android »
        } else {
            Poele.ouvrirAppli(this);
            Poele.demanderRafraichissement(this);
        }
        finish();
    }
}
