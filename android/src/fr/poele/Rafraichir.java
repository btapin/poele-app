package fr.poele;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Relit l'état sur le relais et redessine les widgets (alarme toutes les ~15 min, ouverture de l'appli, réglages). */
public class Rafraichir extends BroadcastReceiver {
    @Override
    public void onReceive(final Context ctx, Intent intent) {
        if (Poele.aucunWidget(ctx)) { Poele.deprogrammer(ctx); return; }
        final PendingResult fin = goAsync();
        new Thread(new Runnable() { public void run() {
            try { Poele.rafraichir(ctx); } finally { fin.finish(); }
        } }).start();
    }
}
