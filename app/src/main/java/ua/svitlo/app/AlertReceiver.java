package ua.svitlo.app;
import android.content.*;
public final class AlertReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  Alerts.scan(c);Alerts.configure(c,Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())||Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()));
 }
}
