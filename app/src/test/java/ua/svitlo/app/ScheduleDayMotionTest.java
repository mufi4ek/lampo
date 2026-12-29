package ua.svitlo.app;

import android.app.Application;
import android.content.Context;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class ScheduleDayMotionTest {
 @Test public void economyModeResetsPreviouslyAnimatedContent(){
  Context context=RuntimeEnvironment.getApplication();
  Alerts.settings(context).edit().putString("powerMode150","economy").commit();
  try {
   View content=new View(context);
   content.setTranslationX(40f);content.setAlpha(.4f);
   Motion.scheduleDay(content,true);
   assertEquals(0f,content.getTranslationX(),0f);
   assertEquals(1f,content.getAlpha(),0f);
   Motion.scheduleDay(content,false);
   assertEquals(0f,content.getTranslationX(),0f);
   assertEquals(1f,content.getAlpha(),0f);
  } finally {Alerts.settings(context).edit().remove("powerMode150").commit();}
 }
}
