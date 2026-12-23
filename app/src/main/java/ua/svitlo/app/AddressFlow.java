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
 private final Runnable resetLookup;
 private final java.util.function.Consumer<String> chooseGroup;
 AddressFlow(MainActivity host,Runnable resetLookup,java.util.function.Consumer<String> chooseGroup){this.host=host;this.resetLookup=resetLookup;this.chooseGroup=chooseGroup;}
 void show(){resetLookup.run();final Dialog[] d=new Dialog[1];d[0]=host.sheet("Додати адресу","Обери спосіб визначення підчерги",l->{
  host.add(l,host.placeOption("pin","Знайти за геолокацією","Визначити адресу та перевірити її",true,()->{d[0].dismiss();host.askLocation();}),14);
  host.add(l,host.placeOption("home","Ввести адресу вручну","Місто, вулиця та номер будинку",false,()->{d[0].dismiss();host.regionPicker(id->host.addressForm(id,"","",""));}),9);
  host.add(l,host.placeOption("zap","Обрати підчергу вручну","Якщо вже знаєш свою підчергу",false,()->{d[0].dismiss();host.regionPicker(chooseGroup);}),9);
 });}
 private EditText addressField(LinearLayout l,String label,String value){
  host.add(l,host.text(label,13,DIM,true),10);EditText e=new EditText(host);e.setSingleLine(true);e.setTextSize(16);e.setTextColor(host.fg(TEXT));e.setHintTextColor(DIM);e.setHint(label);e.setText(value);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(120)});e.setPadding(host.dp(12),host.dp(10),host.dp(12),host.dp(10));e.setBackground(host.shape(0xff303137,12));host.add(l,e,5);return e;
 }
 void addressForm(String id,String city,String street,String house){
  final Dialog[] d=new Dialog[1];d[0]=host.sheet("Перевір адресу","Область, населений пункт, вулиця і будинок",l->{
   final EditText[] fields160=new EditText[3];
   host.add(l,host.placeOption("pin",regionName(id),"Змінити область або оператора",false,()->{String cv=fields160[0].getText().toString(),sv=fields160[1].getText().toString(),hv=fields160[2].getText().toString();d[0].dismiss();host.regionPicker(next->addressForm(next,cv,sv,hv));}),10);
   EditText c=addressField(l,"Населений пункт",city),st=addressField(l,"Вулиця",street),h=addressField(l,"Номер будинку",house);fields160[0]=c;fields160[1]=st;fields160[2]=h;
   if("kyiv-region".equals(id))host.add(l,host.sheetButton("Стара або інша назва вулиці",false,()->{
    List<String> variants=StreetAliases169.alternatives(id,c.getText().toString(),st.getText().toString());
    if(variants.isEmpty()){new AlertDialog.Builder(host).setTitle("Іншу назву не знайдено").setMessage("Пілотний перелік охоплює лише окремі перейменування Білої Церкви. Введи повну назву або перевір джерело.").setNegativeButton("Назад",null).setPositiveButton("Джерело",(x,y)->host.openLink(StreetAliases169.SOURCE)).show();return;}
    String[] names=variants.toArray(new String[0]);new AlertDialog.Builder(host).setTitle("Варіанти з переліку 2022 року").setItems(names,(x,y)->st.setText(names[y])).setNegativeButton("Скасувати",null).setNeutralButton("Джерело",(x,y)->host.openLink(StreetAliases169.SOURCE)).show();
   }),8);
   if("kyiv-region".equals(id))host.add(l,host.sheetButton("Переглянути архівні підказки (Beta)",false,()->{
    String cv=c.getText().toString().trim(),sv=st.getText().toString().trim(),hv=h.getText().toString().trim();
    RemoteCatalog174 remote=host.readCatalog174();
    List<AddressCatalog173.Observation> hints=remote==null?AddressCatalog173.find(id,cv,sv,hv):remote.find(id,cv,sv,hv);
    if(hints.isEmpty()){new AlertDialog.Builder(host).setTitle("Немає підказки").setMessage("Відсутність запису у довіднику не означає відсутність графіка.").setPositiveButton("Добре",null).show();return;}
    host.sheet("Архівна підказка (Beta)",cv+", "+sv+", "+hv,body->{
     host.add(body,host.text("Архівні дані стороннього сервісу, не підтвердження ДТЕК. Дати сторінок, не дати перевірки підчерги оператором.",13,DIM,false),6);
     for(AddressCatalog173.Observation o:hints){host.add(body,host.text(o.date+" · "+o.groups,16,AMBER,true),8);host.add(body,host.sheetButton("Джерело: Без Світла ↗",false,()->host.openLink(o.source)),4);}
     if(AddressCatalog173.ambiguous(hints))host.add(body,host.text("Дані відрізняються або вказано кілька підчерг. Перевір свою підчергу.",13,AMBER,true),6);
     host.add(body,host.sheetButton("Перевірити в ДТЕК ↗",true,()->host.openLink(AddressHints172.OPERATOR)),8);
    });
   }),8);
   if("kyiv-region".equals(id)){
    RemoteCatalog174 saved=host.readCatalog174();TextView info174=host.text(saved==null?"Вбудований довідник · 32 адреси":"Збережений довідник · ревізія "+saved.revision,12,DIM,false);host.add(l,info174,4);
    host.add(l,host.sheetButton("Оновити довідник",false,()->{
     host.loadAddress("Оновлення довідника",()->{try{String raw=host.download(RemoteCatalog174.URL,RemoteCatalog174.LIMIT);RemoteCatalog174.parse(raw);return new JSONObject().put("catalog",raw);}catch(Exception e){return new JSONObject();}},res->{
      if(!d[0].isShowing())return;
      try{RemoteCatalog174 next=RemoteCatalog174.accept(host.readCatalog174(),res.getString("catalog"));if(!host.getSharedPreferences("address_catalog174",android.content.Context.MODE_PRIVATE).edit().putString("snapshot",next.raw).commit())throw new IOException();info174.setText("Збережений довідник · ревізія "+next.revision);Toast.makeText(host,"Довідник оновлено",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(host,"Не вдалося оновити. Попередній довідник збережено.",Toast.LENGTH_LONG).show();}
     },()->{});
    }),6);
   }
   host.add(l,host.text("Наявність області не гарантує доступність адресного довідника. Підчергу підтверджує оператор; збіг назви вулиці не є підтвердженням.",12,DIM,false),6);
   host.add(l,host.sheetButton("Знайти підчергу",true,()->{String cv=c.getText().toString().trim(),sv=st.getText().toString().trim(),hv=h.getText().toString().trim();if(cv.isEmpty()){c.setError("Вкажи населений пункт");return;}if(sv.isEmpty()){st.setError("Вкажи вулицю");return;}if(hv.isEmpty()){h.setError("Вкажи номер будинку");return;}d[0].dismiss();host.resolveEnteredAddress(id,cv,sv,hv);}),14);
   host.add(l,host.text("Адресу буде передано джерелу графіків лише після натискання кнопки пошуку.",12,DIM,false),8);
   if("kyiv-region".equals(id))host.add(l,host.sheetButton("Перевірити адресу на сайті ДТЕК ↗",false,()->host.openLink("https://www.dtek-krem.com.ua/ua/shutdowns")),8);
  });
 }
}
