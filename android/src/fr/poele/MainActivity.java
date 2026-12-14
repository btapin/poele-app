package fr.poele;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Icône de l'appli et appui sur un widget d'état : ouvre la PWA (et relit l'état au passage). */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (!Poele.configure(this)) {
            startActivity(new Intent(this, ReglagesActivity.class));
        } else {
            Poele.ouvrirAppli(this);
            Poele.demanderRafraichissement(this);
        }
        finish();
    }
}
