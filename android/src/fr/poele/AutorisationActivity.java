package fr.poele;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.os.Messenger;

/** Ouverte par Chrome quand la page demande les notifications (« Activer sur ce téléphone ») : pose la question d'Android. */
public class AutorisationActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved != null) return;   // question déjà affichée
        if (Build.VERSION.SDK_INT < 33 || Notifications.autorisees(this)) repondre(); else Notifications.demander(this);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] reponses) {
        if (reponses.length > 0) Notifications.noterReponse(this);
        repondre();
    }

    @SuppressWarnings("deprecation")
    private void repondre() {
        Messenger chrome = getIntent().getParcelableExtra("messenger");
        if (chrome != null) {
            Message m = Message.obtain();
            Bundle b = new Bundle();
            b.putInt("permissionStatus", Notifications.statut(this, getIntent().getStringExtra("notificationChannelName")));
            m.setData(b);
            try { chrome.send(m); } catch (android.os.RemoteException ignore) { }
        }
        finish();
    }
}
