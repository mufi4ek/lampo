package ua.svitlo.app;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import java.util.concurrent.ExecutorService;
final class Updates {
 static void check(MainActivity a, ExecutorService worker, boolean manual) {
  if (!manual) return;
  String url="https://play.google.com/store/apps/details?id="+a.getPackageName();
  try { a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+a.getPackageName())).setPackage("com.android.vending")); }
  catch(Exception e) { try { a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))); } catch(Exception ignored) { Toast.makeText(a,"Google Play недоступний",Toast.LENGTH_LONG).show(); } }
 }
}
