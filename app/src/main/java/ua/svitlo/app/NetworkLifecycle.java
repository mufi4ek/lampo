package ua.svitlo.app;
import static ua.svitlo.app.RegionCatalog.*;
import static ua.svitlo.app.ScheduleData.*;
import static ua.svitlo.app.LampoTheme.*;
import static ua.svitlo.app.LampoViews.*;
import android.app.*; import android.os.*; import android.content.*; import android.net.Uri;
import android.graphics.Typeface; import android.graphics.drawable.GradientDrawable;
import android.view.*; import android.widget.*;
import org.json.*; import java.net.*; import java.io.*; import java.nio.charset.StandardCharsets;
import java.time.*; import java.time.format.DateTimeFormatter; import java.util.*; import java.util.concurrent.*; import java.util.zip.GZIPInputStream;
final class NetworkLifecycle {
 private final MainActivity host;
 NetworkLifecycle(MainActivity host){this.host=host;}
 void watchNetwork(){if(host.watchingNetwork)return;try{if(Build.VERSION.SDK_INT>=33)host.registerReceiver(host.cacheEvents,new IntentFilter(Reliability.ACTION),Context.RECEIVER_NOT_EXPORTED);else host.registerReceiver(host.cacheEvents,new IntentFilter(Reliability.ACTION));host.watchingNetwork=true;host.offlineSeen=!Reliability.validatedInternet127(host);android.net.ConnectivityManager cm=host.getSystemService(android.net.ConnectivityManager.class);if(cm!=null){host.networkCallback=new android.net.ConnectivityManager.NetworkCallback(){@Override public void onLost(android.net.Network n){host.handler.post(()->{if(host.watchingNetwork){host.offlineSeen=!Reliability.validatedInternet127(host);host.refreshHome();Alerts.status(host);}});}@Override public void onAvailable(android.net.Network n){host.handler.post(()->{if(host.watchingNetwork&&host.offlineSeen){host.handler.removeCallbacks(host.networkRefresh);host.handler.postDelayed(host.networkRefresh,2500);}});}@Override public void onCapabilitiesChanged(android.net.Network n,android.net.NetworkCapabilities caps){host.handler.post(()->{if(!host.watchingNetwork)return;boolean nowOffline=!Reliability.validatedInternet127(host);if(nowOffline!=host.offlineSeen){host.offlineSeen=nowOffline;host.refreshHome();Alerts.status(host);if(!nowOffline){host.handler.removeCallbacks(host.networkRefresh);host.handler.postDelayed(host.networkRefresh,2500);}}});}};cm.registerDefaultNetworkCallback(host.networkCallback);}}catch(Exception ignored){}}
 void stopNetwork(){host.handler.removeCallbacks(host.networkRefresh);host.handler.removeCallbacks(host.applyCacheEvents147);host.renderBatch147.clear();if(host.watchingNetwork){try{host.unregisterReceiver(host.cacheEvents);}catch(Exception ignored){}host.watchingNetwork=false;}if(host.networkCallback!=null){try{host.getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(host.networkCallback);}catch(Exception ignored){}host.networkCallback=null;}}
}
