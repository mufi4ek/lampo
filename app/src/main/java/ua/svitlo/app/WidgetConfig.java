package ua.svitlo.app;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
import org.json.*;

public final class WidgetConfig extends Activity {
 @Override public void onCreate(Bundle state){
  super.onCreate(state);int id=getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);setResult(RESULT_CANCELED);AppWidgetManager manager=AppWidgetManager.getInstance(this);if(!ScheduleWidget.valid(manager.getAppWidgetInfo(id),this)){finish();return;}
  LampoTheme theme=new LampoTheme(this,Alerts.settings(this));ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);int p=theme.dp(18);root.setPadding(p,p,p,p);root.setBackgroundColor(theme.surface(LampoTheme.BG));scroll.addView(root);setContentView(scroll);
  TextView title=new TextView(this);title.setText("ЛампоСвіт · Віджет");title.setTextSize(24);title.setTextColor(theme.fg(LampoTheme.TEXT));root.addView(title);
  TextView hint=new TextView(this);hint.setText("Обери адресу. Кожен віджет налаштовується окремо; розмір можна змінити на робочому столі.");hint.setTextColor(theme.fg(LampoTheme.DIM));hint.setPadding(0,p,0,p);root.addView(hint);
  JSONArray addresses=Alerts.places(this);LampoViews.Toggle exact=new LampoViews.Toggle(this,theme,"Показувати повну адресу",ScheduleWidget.config(this).getBoolean(id+"_showAddress",false));root.addView(exact);LampoViews.Toggle glass=new LampoViews.Toggle(this,theme,"Скляний ефект віджета",ScheduleWidget.config(this).getBoolean(id+"_glass",false));root.addView(glass);
  int current=ScheduleWidget.index(this,id,addresses);
  if(addresses.length()==0){TextView empty=new TextView(this);empty.setText("Спочатку додай адресу в ЛампоСвіт.");empty.setTextColor(theme.fg(LampoTheme.TEXT));root.addView(empty);Button open=new Button(this);open.setText("Відкрити застосунок");root.addView(open);open.setOnClickListener(v->{startActivity(new Intent(this,MainActivity.class));finish();});}
  for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a==null)continue;Button b=new Button(this);b.setAllCaps(false);b.setText(Alerts.label(a)+(i==current?" · Обрано":""));root.addView(b);b.setOnClickListener(v->{ScheduleWidget.config(this).edit().putBoolean(id+"_glass",glass.isChecked()).apply();ScheduleWidget.bind(this,id,a,exact.isChecked());ScheduleWidget.update(this,manager,id);Alerts.configure(this,true);Alerts.scan(this);setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id));finish();});}
  Button cancel=new Button(this);cancel.setText("Скасувати");root.addView(cancel);cancel.setOnClickListener(v->finish());Motion.wire(root);
 }
}
