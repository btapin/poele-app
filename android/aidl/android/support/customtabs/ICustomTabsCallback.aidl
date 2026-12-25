package android.support.customtabs;

import android.net.Uri;
import android.os.Bundle;

/** Protocole de Chrome (androidx.browser) : retours d'une session. Les numéros sont ceux de l'original, ne pas les changer. */
interface ICustomTabsCallback {
    oneway void onNavigationEvent(int navigationEvent, in Bundle extras) = 1;
    oneway void extraCallback(String callbackName, in Bundle args) = 2;
    void onMessageChannelReady(in Bundle extras) = 3;
    void onPostMessage(String message, in Bundle extras) = 4;
    oneway void onRelationshipValidationResult(int relation, in Uri origin, boolean result, in Bundle extras) = 5;
    Bundle extraCallbackWithResult(String callbackName, in Bundle args) = 6;
}
