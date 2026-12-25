package fr.poele;

import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.Locale;

/** Droit d'afficher des notifications, commun à l'ouverture de l'appli et au service appelé par Chrome. */
final class Notifications {
    // Valeurs attendues par Chrome (browserservices.permissiondelegation.PermissionStatus)
    static final int OUI = 0, NON = 1, A_DEMANDER = 2;
    private static final String PERMISSION = "android.permission.POST_NOTIFICATIONS";

    private Notifications() { }

    static NotificationManager gestionnaire(Context ctx) {
        return (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    static boolean autorisees(Context ctx) { return gestionnaire(ctx).areNotificationsEnabled(); }

    /** Autorisées pour l'appli, et canal non coupé dans les réglages d'Android. */
    static boolean autorisees(Context ctx, String canal) {
        if (!autorisees(ctx)) return false;
        if (Build.VERSION.SDK_INT < 26 || canal == null) return true;
        NotificationChannel c = gestionnaire(ctx).getNotificationChannel(idCanal(canal));
        return c == null || c.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static String idCanal(String nom) { return nom.toLowerCase(Locale.ROOT).replace(' ', '_') + "_channel_id"; }

    static boolean dejaDemande(Context ctx) { return Poele.prefs(ctx).getBoolean("notifDemandees", false); }
    static void noterReponse(Context ctx) { Poele.prefs(ctx).edit().putBoolean("notifDemandees", true).apply(); }

    static void demander(Activity a) { a.requestPermissions(new String[]{PERMISSION}, 1); }

    static int statut(Context ctx, String canal) {
        if (autorisees(ctx, canal)) return OUI;
        boolean accordee = Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED;
        return accordee || dejaDemande(ctx) ? NON : A_DEMANDER;
    }
}
