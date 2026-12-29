package ua.svitlo.app;
import android.content.Context;
import android.content.SharedPreferences;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {28, 35}, application = android.app.Application.class)
public class AndroidRuntime182Test {
 @Test public void preferencesSurviveReopen() {
  Context context = RuntimeEnvironment.getApplication();
  SharedPreferences p = context.getSharedPreferences("runtime182", Context.MODE_PRIVATE);
  assertTrue(p.edit().putString("group", "2.1").commit());
  assertEquals("2.1", context.getSharedPreferences("runtime182", Context.MODE_PRIVATE).getString("group", ""));
  assertTrue(p.edit().clear().commit());
 }
}
