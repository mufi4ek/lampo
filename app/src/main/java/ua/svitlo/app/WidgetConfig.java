package ua.svitlo.app;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
import org.json.*;

public final class WidgetConfig extends Activity {
 @Override public void onCreate(Bundle state){super.onCreate(state);int id=getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);setResult(RESULT_CANCELED);if(id==AppWidgetManager.INVALID_APPWIDGET_ID){finish();return;}
  AppWidgetManager manager=AppWidgetManager.getInstance(this);AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);if(info==null||!new ComponentName(this,ScheduleWidget.class).equals(info.provider)){finish();return;}
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);int p=(int)(20*getResources().getDisplayMetrics().density);root.setPadding(p,p,p,p);setContentView(root);
  TextView title=new TextView(this);title.setText("Обери адресу для віджета");title.setTextSize(22);root.addView(title);JSONArray addresses=Alerts.places(this);CheckBox full=new CheckBox(this);full.setText("Розширений графік");root.addView(full);
  if(addresses.length()==0){TextView empty=new TextView(this);empty.setText("Спочатку додай адресу в ЛампоСвіт.");root.addView(empty);}
  for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a==null)continue;Button b=new Button(this);b.setText(Alerts.label(a));root.addView(b);b.setOnClickListener(v->{ScheduleWidget.config(this).edit().putString(id+"_region",a.optString("region")).putString(id+"_group",a.optString("group")).putBoolean(id+"_expanded",full.isChecked()).apply();ScheduleWidget.update(this,manager,id);Alerts.configure(this,true);setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id));finish();});}
 }
}
