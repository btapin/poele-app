package fr.poele;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.support.customtabs.trusted.ITrustedWebActivityService;

/**
 * Chrome confie ici les notifications de la page (Web Push) : elles s'affichent au nom de « Poêle », avec son icône.
 * Seul le navigateur qui ouvre l'appli (paquet et signature retenus par Navigateur) a le droit d'appeler ce service.
 */
public class NotificationsService extends Service {
    private static final String K = "android.support.customtabs.trusted.";

    @Override
    public IBinder onBind(Intent i) { return binder; }

    private final ITrustedWebActivityService.Stub binder = new ITrustedWebActivityService.Stub() {
        @Override
        public Bundle notifyNotificationWithChannel(Bundle args) {
            verifier();
            Notification n = args.getParcelable(K + "NOTIFICATION");
            String nom = args.getString(K + "CHANNEL_NAME");
            if (n == null || !Notifications.autorisees(NotificationsService.this)) return resultat(false);
            NotificationManager nm = Notifications.gestionnaire(NotificationsService.this);
            if (Build.VERSION.SDK_INT >= 26) {
                String id = Notifications.idCanal(nom);
                nm.createNotificationChannel(new NotificationChannel(id, nom, NotificationManager.IMPORTANCE_DEFAULT));
                if (!Notifications.autorisees(NotificationsService.this, nom)) return resultat(false);
                n = Notification.Builder.recoverBuilder(NotificationsService.this, n).setChannelId(id).build();
            }
            nm.notify(args.getString(K + "PLATFORM_TAG"), args.getInt(K + "PLATFORM_ID"), n);
            return resultat(true);
        }

        @Override
        public void cancelNotification(Bundle args) {
            verifier();
            Notifications.gestionnaire(NotificationsService.this).cancel(args.getString(K + "PLATFORM_TAG"), args.getInt(K + "PLATFORM_ID"));
        }

        @Override
        public Bundle getActiveNotifications() {
            verifier();
            Bundle b = new Bundle();
            b.putParcelableArray(K + "ACTIVE_NOTIFICATIONS", Notifications.gestionnaire(NotificationsService.this).getActiveNotifications());
            return b;
        }

        @Override
        public Bundle areNotificationsEnabled(Bundle args) {
            verifier();
            return resultat(Notifications.autorisees(NotificationsService.this, args.getString(K + "CHANNEL_NAME")));
        }

        @Override
        public int getSmallIconId() { verifier(); return R.drawable.icone_notification; }

        @Override
        public Bundle getSmallIconBitmap() {
            verifier();
            Bundle b = new Bundle();
            b.putParcelable(K + "SMALL_ICON_BITMAP", BitmapFactory.decodeResource(getResources(), R.drawable.icone_notification));
            return b;
        }

        @Override
        public Bundle extraCommand(String commande, Bundle args, IBinder retour) {
            verifier();
            Bundle b = new Bundle();
            String canal = args == null ? null : args.getString("notificationChannelName");
            if ("checkNotificationPermission".equals(commande)) {
                b.putInt("permissionStatus", Notifications.statut(NotificationsService.this, canal));
                b.putBoolean("success", true);
            } else if ("getNotificationPermissionRequestPendingIntent".equals(commande)) {
                Intent i = new Intent(NotificationsService.this, AutorisationActivity.class).putExtra("notificationChannelName", canal);
                // Modifiable : Chrome y ajoute le « messenger » qui recevra la réponse
                int f = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                b.putParcelable("notificationPermissionRequestPendingIntent", PendingIntent.getActivity(NotificationsService.this, 0, i, f));
                b.putBoolean("success", true);
            } else {
                b.putBoolean("success", false);
            }
            return b;
        }
    };

    private void verifier() {
        if (!Navigateur.estLeNavigateur(this, Binder.getCallingUid())) throw new SecurityException("Appelant inconnu");
    }

    private static Bundle resultat(boolean ok) {
        Bundle b = new Bundle();
        b.putBoolean(K + "NOTIFICATION_SUCCESS", ok);
        return b;
    }
}
