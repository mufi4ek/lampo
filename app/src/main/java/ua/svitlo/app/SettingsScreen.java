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
final class SettingsScreen {
 private final MainActivity a;
 private final LinearLayout root;
 private final SharedPreferences prefs;
 private final boolean advanced;
 private final Runnable statistics,toggleAdvanced;
 SettingsScreen(MainActivity a,LinearLayout root,SharedPreferences prefs,boolean advanced,Runnable statistics,Runnable toggleAdvanced){this.a=a;this.root=root;this.prefs=prefs;this.advanced=advanced;this.statistics=statistics;this.toggleAdvanced=toggleAdvanced;}
 void show(){a.add(root,a.text("Налаштування",25,TEXT,true),12);
  LinearLayout tools=a.groupSettings8("ГРАФІКИ ТА АДРЕСИ");a.settingsRow8(tools,"Мої адреси",a::manageAddresses);a.settingsRow8(tools,"Автовибір за геолокацією (Beta)",a::locationSettings150);a.settingsRow8(tools,"Автовибір за розкладом (Beta)",a::scheduleAddressSettings150);a.settingsRow8(tools,"Статистика",statistics);a.settingsRow8(tools,"Історія змін графіка",a::historyPage);a.settingsRow8(tools,"Планування зі світлом",a::planning);a.settingsRow8(tools,"Порівняти графіки",a::compareSchedules);
  LinearLayout notify=a.groupSettings8("СПОВІЩЕННЯ ТА ВІДЖЕТИ");a.settingsRow8(notify,"Віджети Android",a::widgetSettings);a.settingsRow8(notify,"Історія сповіщень",a::notificationHistory);
  Toggle ongoing=a.alertSwitch("Постійний статус закріпленої адреси",prefs.getBoolean("ongoing",true));ongoing.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("ongoing",on).apply();if(on&&Build.VERSION.SDK_INT>=33&&!Alerts.allowed(a))a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);Alerts.configure(a,true);Alerts.scan(a);});a.add(notify,ongoing,10);a.add(notify,a.text("Закріпи основну адресу в меню адрес. Без закріпленої адреси постійний статус не показується.",12,DIM,false),4);a.settingsRow8(notify,"Увімкнути рекомендовані сповіщення",a::recommendedNotifications123);
  LinearLayout look=a.groupSettings8("ОФОРМЛЕННЯ");a.settingsRow8(look,"Тема оформлення",a::themePicker);a.settingsRow8(look,"Вигляд головного екрана",a::homeSettings);a.settingsRow8(look,"Колір акценту",a::accentPicker);a.settingsRow8(look,"Погода у шапці",a::weatherSettings150);
  LinearLayout info125=a.groupSettings8("ІНФОРМАЦІЯ");a.settingsRow8(info125,"Про застосунок\nВерсія "+a.versionDisplay125(),a::about);
  LinearLayout more=a.panel();more.setPadding(a.dp(12),a.dp(2),a.dp(12),a.dp(2));a.settingsRow8(more,advanced?"Згорнути додаткові налаштування":"Додаткові налаштування",toggleAdvanced);a.add(root,more,15);
  if(advanced){LinearLayout extraTools=a.groupSettings8("ІНСТРУМЕНТИ");a.settingsRow8(extraTools,"Плитка швидких налаштувань",a::tileSettings);a.settingsRow8(extraTools,"З’єднання та економія",a::reliabilitySettings);a.settingsRow8(extraTools,"Перевірити сповіщення",a::notificationTest);if(Build.VERSION.SDK_INT>=31)a.settingsRow8(extraTools,"Точні нагадування Android",a::exactReminderSettings);a.settingsRow8(extraTools,"Резервна копія",a::backupMenu);a.settingsRow8(extraTools,"Мої посилання",a::manageShares);
  LinearLayout extras=a.groupSettings8("СПІЛЬНОТА ТА ОФОРМЛЕННЯ");a.communityPreferences(extras);Toggle snow=a.alertSwitch("Зимове оформлення",prefs.getBoolean("snow",false));snow.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("snow",on).apply();a.renderAfterToggle();});a.add(extras,snow,12);if(a.snowEnabled()&&(Reliability.saver(a)||a.simpleHome()))a.add(extras,a.text("Анімацію призупинено в режимі економії або спрощеному режимі; прикраси залишаються.",12,DIM,false),4);
  LinearLayout privacy=a.groupSettings8("ОНОВЛЕННЯ ТА ПРИВАТНІСТЬ");a.settingsRow8(privacy,"Перевірити оновлення в Google Play",a::checkUpdate);Toggle consent=a.alertSwitch("Статистика використання",prefs.getBoolean("telemetry",true));consent.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("telemetry",on).putBoolean("telemetryNoticeSeen",true).apply();if(on)a.sendUsage();else a.withdrawUsage();});a.add(privacy,consent,12);a.add(privacy,a.text("Випадковий ідентифікатор установки та версія застосунку. Без адрес, координат та історії дій. Можна вимкнути будь-коли.",13,DIM,false),4);
  LinearLayout help=a.groupSettings8("ПІДТРИМКА");a.settingsRow8(help,"Повідомити про помилку",a::bugReport);a.settingsRow8(help,"Підтримка",()->a.openLink("https://lampo-svit.pp.ua/support"));}
 }
}
