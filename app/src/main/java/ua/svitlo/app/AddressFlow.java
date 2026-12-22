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
final class AddressFlow {
 private final MainActivity host;
 AddressFlow(MainActivity host){this.host=host;}
 void show(){host.recheckIndex=-1;host.pendingLookupPath=null;final Dialog[] d=new Dialog[1];d[0]=host.sheet("Додати адресу","Обери спосіб визначення підчерги",l->{
  host.add(l,host.placeOption("pin","Знайти за геолокацією","Визначити адресу та перевірити її",true,()->{d[0].dismiss();host.askLocation();}),14);
  host.add(l,host.placeOption("home","Ввести адресу вручну","Місто, вулиця та номер будинку",false,()->{d[0].dismiss();host.regionPicker(id->host.addressForm(id,"","",""));}),9);
  host.add(l,host.placeOption("zap","Обрати підчергу вручну","Якщо вже знаєш свою підчергу",false,()->{d[0].dismiss();host.regionPicker(id->{host.lookupRegion=id;host.choose();});}),9);
 });}
}
