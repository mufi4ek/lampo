package ua.svitlo.app;
import android.content.*;
import android.util.Log;
public final class AlertReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  String action=i.getAction();
  boolean restart=Intent.ACTION_BOOT_COMPLETED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
  // Post from disk before scanning reminders, refreshing widgets or waiting for the API.
  try{Alerts.status(c);}catch(RuntimeException e){Log.w("LampoAlerts","Local status restore failed",e);}
  if(restart){
   try{Alerts.scheduleStatusRestore(c);}catch(RuntimeException e){Log.w("LampoAlerts","Status retry scheduling failed",e);}
  }
  try{Alerts.configure(c,restart);}catch(RuntimeException e){Log.w("LampoAlerts","Alert configuration failed",e);}
  try{Alerts.scan(c);}catch(RuntimeException e){Log.w("LampoAlerts","Reminder scan failed",e);}
 }
}
