package fr.poele;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.support.customtabs.ICustomTabsCallback;
import android.support.customtabs.ICustomTabsService;
import android.util.Base64;

import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Affiche l'appli en plein écran dans Chrome (« Trusted Web Activity ») : même moteur, donc mêmes réglages, même jeton et
 * mêmes notifications que la PWA. Chrome retire sa barre d'adresse quand https://btapin.github.io/.well-known/assetlinks.json
 * désigne cette appli et sa clé de signature ; sinon la page s'ouvre quand même, avec la barre.
 * Écrit sans androidx.browser pour garder un build sans Gradle.
 */
final class Navigateur implements ServiceConnection {
    private static final String CHROME = "com.android.chrome";
    private static final String SERVICE = "android.support.customtabs.action.CustomTabsService";
    private static final int FOND = 0xFF16130F;
    private static final long DELAI_MS = 4000;       // Chrome ne répond pas : on ouvre sans session

    private final Activity activite;
    private final Uri adresse;
    private final String paquet;
    private final Handler fil = new Handler(Looper.getMainLooper());
    private final Runnable secours = new Runnable() { public void run() { lancer(null); } };
    private boolean lie, lance;

    /** La session vit tant que cet objet existe côté appli ; ses messages ne nous servent pas. */
    private final ICustomTabsCallback.Stub retours = new ICustomTabsCallback.Stub() {
        @Override public void onNavigationEvent(int e, Bundle x) { }
        @Override public void extraCallback(String n, Bundle x) { }
        @Override public void onMessageChannelReady(Bundle x) { }
        @Override public void onPostMessage(String m, Bundle x) { }
        @Override public void onRelationshipValidationResult(int r, Uri o, boolean ok, Bundle x) { }
        @Override public Bundle extraCallbackWithResult(String n, Bundle x) { return null; }
    };

    Navigateur(Activity activite, Uri adresse) {
        this.activite = activite;
        this.adresse = adresse;
        this.paquet = choisir(activite);
    }

    void ouvrir() {
        if (paquet == null) { lancer(null); return; }
        memoriser(activite, paquet);
        try {
            lie = activite.bindService(new Intent(SERVICE).setPackage(paquet), this, Context.BIND_AUTO_CREATE);
        } catch (RuntimeException e) {
            lie = false;
        }
        if (lie) fil.postDelayed(secours, DELAI_MS); else lancer(null);
    }

    void fermer() {
        fil.removeCallbacks(secours);
        lance = true;
        if (lie) { lie = false; activite.unbindService(this); }
    }

    @Override
    public void onServiceConnected(ComponentName nom, IBinder binder) {
        if (lance) return;
        boolean ok = false;
        try {
            ICustomTabsService s = ICustomTabsService.Stub.asInterface(binder);
            s.warmup(0);
            ok = s.newSession(retours);
        } catch (Exception ignore) { }
        lancer(ok ? retours : null);
    }

    @Override public void onServiceDisconnected(ComponentName nom) { }

    private void lancer(IBinder session) {
        if (lance) return;
        lance = true;
        fil.removeCallbacks(secours);
        Intent i = new Intent(Intent.ACTION_VIEW, adresse).setPackage(paquet);
        Bundle b = new Bundle();
        b.putBinder("android.support.customtabs.extra.SESSION", session);   // même vide : onglet intégré à l'appli
        i.putExtras(b);
        i.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", FOND);
        i.putExtra("androidx.browser.customtabs.extra.NAVIGATION_BAR_COLOR", FOND);
        if (session != null) i.putExtra("android.support.customtabs.extra.LAUNCH_AS_TRUSTED_WEB_ACTIVITY", true);
        try {
            activite.startActivity(i);
        } catch (RuntimeException e) {
            android.widget.Toast.makeText(activite, "Aucun navigateur pour ouvrir l'appli : installe ou réactive Chrome",
                    android.widget.Toast.LENGTH_LONG).show();
            activite.finish();
        }
    }

    // ------------------------------------------------------------------ choix du navigateur

    /** Chrome d'abord (c'est là que sont les réglages de la PWA), sinon un autre navigateur ; jamais cette appli elle-même. */
    private static String choisir(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        if (pm.resolveService(new Intent(SERVICE).setPackage(CHROME), 0) != null) return CHROME;
        for (ResolveInfo r : pm.queryIntentServices(new Intent(SERVICE), 0)) return r.serviceInfo.packageName;
        Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/")).addCategory(Intent.CATEGORY_BROWSABLE);
        for (ResolveInfo r : pm.queryIntentActivities(web, PackageManager.MATCH_ALL)) {
            if (!ctx.getPackageName().equals(r.activityInfo.packageName)) return r.activityInfo.packageName;
        }
        return null;
    }

    /** Retient le navigateur et sa signature : lui seul pourra afficher des notifications par NotificationsService. */
    private static void memoriser(Context ctx, String paquet) {
        String s = signature(ctx, paquet);
        if (s != null) Poele.prefs(ctx).edit().putString("navigateur", paquet).putString("navigateurSignature", s).apply();
    }

    /** L'appelant (uid) est-il le navigateur retenu, avec la même signature ? */
    static boolean estLeNavigateur(Context ctx, int uid) {
        String attendu = Poele.prefs(ctx).getString("navigateur", ""), s = Poele.prefs(ctx).getString("navigateurSignature", "");
        String[] paquets = ctx.getPackageManager().getPackagesForUid(uid);
        return !s.isEmpty() && paquets != null && Arrays.asList(paquets).contains(attendu) && s.equals(signature(ctx, attendu));
    }

    @SuppressWarnings("deprecation")
    private static String signature(Context ctx, String paquet) {
        try {
            PackageInfo p = ctx.getPackageManager().getPackageInfo(paquet, PackageManager.GET_SIGNATURES);
            if (p.signatures == null || p.signatures.length == 0) return null;
            String[] t = new String[p.signatures.length];
            for (int k = 0; k < t.length; k++) {
                Signature x = p.signatures[k];
                t[k] = Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(x.toByteArray()), Base64.NO_WRAP);
            }
            Arrays.sort(t);
            return Arrays.toString(t);
        } catch (Exception e) {
            return null;
        }
    }
}
