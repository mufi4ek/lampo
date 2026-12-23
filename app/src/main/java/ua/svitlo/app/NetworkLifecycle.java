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
 private android.net.ConnectivityManager.NetworkCallback networkCallback;
 private boolean watchingNetwork,offlineSeen;
 private long lastReconnect;
 void markOffline(){offlineSeen=true;}
 private final Runnable networkRefresh;
 private Runnable networkRefreshSafe(){return networkRefresh;}
 NetworkLifecycle(MainActivity host){this.host=host;
 networkRefresh=()->{if(!this.host.isDestroyed()&&!this.host.isFinishing()&&watchingNetwork&&Reliability.validatedInternet127(this.host)){long now=SystemClock.elapsedRealtime();if(now-lastReconnect<30000&&lastReconnect>0){this.host.handler.postDelayed(networkRefreshSafe(),30000-(now-lastReconnect));return;}lastReconnect=now;this.host.resetNetworkAttempt();offlineSeen=false;this.host.refreshHome();this.host.refresh(false,false);Alerts.configure(this.host,true);Alerts.status(this.host);}};
 }
 void watchNetwork(){if(watchingNetwork)return;try{if(Build.VERSION.SDK_INT>=33)host.registerReceiver(host.cacheEvents,new IntentFilter(Reliability.ACTION),Context.RECEIVER_NOT_EXPORTED);else host.registerReceiver(host.cacheEvents,new IntentFilter(Reliability.ACTION));watchingNetwork=true;offlineSeen=!Reliability.validatedInternet127(host);android.net.ConnectivityManager cm=host.getSystemService(android.net.ConnectivityManager.class);if(cm!=null){networkCallback=new android.net.ConnectivityManager.NetworkCallback(){@Override public void onLost(android.net.Network n){host.handler.post(()->{if(watchingNetwork){offlineSeen=!Reliability.validatedInternet127(host);host.refreshHome();Alerts.status(host);}});}@Override public void onAvailable(android.net.Network n){host.handler.post(()->{if(watchingNetwork&&offlineSeen){host.handler.removeCallbacks(networkRefresh);host.handler.postDelayed(networkRefresh,2500);}});}@Override public void onCapabilitiesChanged(android.net.Network n,android.net.NetworkCapabilities caps){host.handler.post(()->{if(!watchingNetwork)return;boolean nowOffline=!Reliability.validatedInternet127(host);if(nowOffline!=offlineSeen){offlineSeen=nowOffline;host.refreshHome();Alerts.status(host);if(!nowOffline){host.handler.removeCallbacks(networkRefresh);host.handler.postDelayed(networkRefresh,2500);}}});}};cm.registerDefaultNetworkCallback(networkCallback);}}catch(Exception ignored){}}
 void stopNetwork(){host.handler.removeCallbacks(networkRefresh);host.handler.removeCallbacks(host.applyCacheEvents147);host.renderBatch147.clear();if(watchingNetwork){try{host.unregisterReceiver(host.cacheEvents);}catch(Exception ignored){}watchingNetwork=false;}if(networkCallback!=null){try{host.getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(networkCallback);}catch(Exception ignored){}networkCallback=null;}}
}
