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
final class OverviewScreen {
 private final MainActivity host;
 private final LinearLayout root;
 private final JSONArray addresses;
 private final List<Integer> order;
 private final java.util.function.IntConsumer select,actions;
 private final Runnable planning;
 OverviewScreen(MainActivity host,LinearLayout root,JSONArray addresses,List<Integer> order,java.util.function.IntConsumer select,java.util.function.IntConsumer actions,Runnable planning){this.host=host;this.root=root;this.addresses=addresses;this.order=order;this.select=select;this.actions=actions;this.planning=planning;}
 void render(){boolean offline=!Reliability.validatedInternet127(host);if(offline){LinearLayout warning=host.panel();warning.setBackground(host.shape(0xff393324,14));host.add(warning,host.text("Немає інтернету. Зміни графіка можуть надійти із затримкою.",13,AMBER,true),0);host.add(root,warning,10);}ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int at=now.getHour()*2+now.getMinute()/30;Map<String,AddressSchedules.Snapshot> snapshots=new HashMap<>();for(int index:order){JSONObject p=addresses.optJSONObject(index);if(p==null)continue;String r=p.optString("region","kyiv-region"),g=p.optString("group");AddressSchedules.Snapshot s=snapshots.get(r);if(s==null){s=AddressSchedules.read(host,r);snapshots.put(r,s);}String f=Reliability.freshness(s.data,r,s.checked,System.currentTimeMillis());int[] today=ScheduleData.slots(s.data,g,now.toLocalDate()),tomorrow=ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1));boolean current="current".equals(f)&&!offline&&!Reliability.suspended(s.data);boolean cached=!current&&Reliability.showSaved131(s.data,r,today);boolean suspended=Reliability.suspended(s.data);int state=(current||cached&&!suspended)?today[at]:Schedule.UNKNOWN;String display=suspended?("suspended".equals(f)&&!offline?"suspended":"cached-suspended"):cached?"cached":f;AddressCard card=new AddressCard(host,host.theme,host.placeName(p),g.replace("GPV",""),host.placeIcon(p),host.placeColor(p),state,display,suspended?Collections.emptyList():cached?AddressPreview.cachedIntervals(today,tomorrow,at,true):AddressPreview.intervals(today,tomorrow,at,current),()->select.accept(index),()->actions.accept(index));host.add(root,card,10);}
  host.add(root,host.text("За графіками операторів",11,DIM,false),9);host.add(root,host.action("Спільні години зі світлом",planning),9);
 }
}

