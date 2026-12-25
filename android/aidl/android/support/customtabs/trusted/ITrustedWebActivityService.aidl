package android.support.customtabs.trusted;

import android.os.Bundle;

/** Protocole de Chrome (androidx.browser) : notifications confiées à l'appli. Numéros de l'original, ne pas les changer. */
interface ITrustedWebActivityService {
    Bundle notifyNotificationWithChannel(in Bundle args) = 1;
    void cancelNotification(in Bundle args) = 2;
    int getSmallIconId() = 3;
    Bundle getActiveNotifications() = 4;
    Bundle areNotificationsEnabled(in Bundle args) = 5;
    Bundle getSmallIconBitmap() = 6;
    Bundle extraCommand(String commandName, in Bundle args, in IBinder callback) = 8;
}
