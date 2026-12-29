package ro.ioscc;
import android.service.notification.*;
public class NotifService extends NotificationListenerService {
  static NotifService me;
  @Override public void onListenerConnected() { me = this; }
  @Override public void onListenerDisconnected() { me = null; }
  @Override public void onNotificationPosted(StatusBarNotification n) { PanelService.changed(); }
  @Override public void onNotificationRemoved(StatusBarNotification n) { PanelService.changed(); }
}
