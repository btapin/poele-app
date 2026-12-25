package android.support.customtabs;

import android.support.customtabs.ICustomTabsCallback;

/** Protocole de Chrome (androidx.browser), réduit à ce que l'appli utilise. Numéros de l'original, ne pas les changer. */
interface ICustomTabsService {
    boolean warmup(long flags) = 1;
    boolean newSession(in ICustomTabsCallback callback) = 2;
}
