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
final class PlacesScreen {
 private final MainActivity host;
 private final JSONArray addresses;
 private final int selected;
 private final java.util.function.IntConsumer select,actions;
 private final Runnable sort,add;
 PlacesScreen(MainActivity host,JSONArray addresses,int selected,java.util.function.IntConsumer select,java.util.function.IntConsumer actions,Runnable sort,Runnable add){this.host=host;this.addresses=addresses;this.selected=selected;this.select=select;this.actions=actions;this.sort=sort;this.add=add;}
 void show(){final Dialog[] d=new Dialog[1];d[0]=host.sheet("Збережені адреси","Натисни, щоб обрати · затисни для налаштувань",l->{
  ScrollView sc=new ScrollView(host){@Override protected void onMeasure(int w,int h){int cap=Math.min(host.dp(460),(int)(host.getResources().getDisplayMetrics().heightPixels*.48f));super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(cap,View.MeasureSpec.AT_MOST));}};sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(false);LinearLayout items=host.column();sc.addView(items);
  for(int i=0;i<addresses.length();i++){final int n=i;JSONObject a=addresses.optJSONObject(i);if(a==null)continue;LinearLayout item=host.row();item.setPadding(host.dp(12),host.dp(12),host.dp(8),host.dp(12));item.setMinimumHeight(host.dp(86));item.setBackground(host.placeBackground(i==selected));host.fixed(item,new Glyph(host,host.theme,host.placeIcon(a),host.placeColor(a)),30,34,0);LinearLayout labels=host.column();host.add(labels,host.text(host.placeName(a)+(a.optBoolean("pinned",false)?" · Основне":""),16,TEXT,true),0);host.add(labels,host.text(host.placeDetail(a),13,DIM,false),4);host.weighted(item,labels,10);TextView more=host.text("⋯",24,AMBER,true);more.setGravity(Gravity.CENTER);more.setContentDescription("Налаштування місця");host.fixed(item,more,44,44,4);more.setOnClickListener(v->{d[0].dismiss();actions.accept(n);});item.setOnClickListener(v->{d[0].dismiss();select.accept(n);});item.setOnLongClickListener(v->{d[0].dismiss();actions.accept(n);return true;});host.add(items,item,8);}
  if(addresses.length()>0)host.add(l,sc,6);else host.add(l,host.text("Немає збережених місць",14,DIM,false),14);
  host.add(l,host.sheetButton("Сортувати адреси",false,()->{d[0].dismiss();sort.run();}),8);host.add(l,host.sheetButton("+  Додати адресу",true,()->{d[0].dismiss();add.run();}),14);
 });}
}
