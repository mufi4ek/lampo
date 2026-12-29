package ua.svitlo.app;

import android.app.Application;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

public final class LampoApplication extends Application {
 @Override public void onCreate() {
  super.onCreate();
  FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
      PlayIntegrityAppCheckProviderFactory.getInstance(), true);
  new Thread(()->ApiAuth.warmUp(this),"app-check-init").start();
 }
}

