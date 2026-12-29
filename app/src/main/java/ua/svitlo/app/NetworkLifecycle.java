package ua.svitlo.app;
import android.app.Activity;
import android.content.*;
import android.os.*;
final class NetworkLifecycle {
 private final Activity host;
 private final Handler handler;
 private final BroadcastReceiver cacheEvents;
 private final Runnable refreshHome, reconnect, clearCacheEvents;
 private android.net.ConnectivityManager.NetworkCallback networkCallback;
 private boolean watchingNetwork,offlineSeen;
 private long lastReconnect;
 void markOffline(){offlineSeen=true;}
 private final Runnable networkRefresh;
 private Runnable networkRefreshSafe(){return networkRefresh;}
 NetworkLifecycle(Activity host, Handler handler, BroadcastReceiver cacheEvents, Runnable refreshHome, Runnable reconnect, Runnable clearCacheEvents){this.host=host;this.handler=handler;this.cacheEvents=cacheEvents;this.refreshHome=refreshHome;this.reconnect=reconnect;this.clearCacheEvents=clearCacheEvents;
 networkRefresh=()->{if(!this.host.isDestroyed()&&!this.host.isFinishing()&&watchingNetwork&&Reliability.validatedInternet127(this.host)){long now=SystemClock.elapsedRealtime();if(now-lastReconnect<30000&&lastReconnect>0){handler.postDelayed(networkRefreshSafe(),30000-(now-lastReconnect));return;}lastReconnect=now;offlineSeen=false;reconnect.run();Alerts.configure(this.host,true);Alerts.status(this.host);}};
 }
 void watchNetwork(){if(watchingNetwork)return;try{if(Build.VERSION.SDK_INT>=33)host.registerReceiver(cacheEvents,new IntentFilter(Reliability.ACTION),Context.RECEIVER_NOT_EXPORTED);else host.registerReceiver(cacheEvents,new IntentFilter(Reliability.ACTION));watchingNetwork=true;offlineSeen=!Reliability.validatedInternet127(host);android.net.ConnectivityManager cm=host.getSystemService(android.net.ConnectivityManager.class);if(cm!=null){networkCallback=new android.net.ConnectivityManager.NetworkCallback(){@Override public void onLost(android.net.Network n){handler.post(()->{if(watchingNetwork){offlineSeen=!Reliability.validatedInternet127(host);refreshHome.run();Alerts.status(host);}});}@Override public void onAvailable(android.net.Network n){handler.post(()->{if(watchingNetwork&&offlineSeen){handler.removeCallbacks(networkRefresh);handler.postDelayed(networkRefresh,2500);}});}@Override public void onCapabilitiesChanged(android.net.Network n,android.net.NetworkCapabilities caps){handler.post(()->{if(!watchingNetwork)return;boolean nowOffline=!Reliability.validatedInternet127(host);if(nowOffline!=offlineSeen){offlineSeen=nowOffline;refreshHome.run();Alerts.status(host);if(!nowOffline){handler.removeCallbacks(networkRefresh);handler.postDelayed(networkRefresh,2500);}}});}};cm.registerDefaultNetworkCallback(networkCallback);}}catch(Exception ignored){}}
 void stopNetwork(){handler.removeCallbacks(networkRefresh);clearCacheEvents.run();if(watchingNetwork){try{host.unregisterReceiver(cacheEvents);}catch(Exception ignored){}watchingNetwork=false;}if(networkCallback!=null){try{host.getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(networkCallback);}catch(Exception ignored){}networkCallback=null;}}
}
