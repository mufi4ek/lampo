package ua.svitlo.app;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static ua.svitlo.app.LampoTheme.*;
import static ua.svitlo.app.LampoViews.*;

/** Compact full-width address card. The whole card opens the selected address. */
final class AddressCard extends LinearLayout {
 private final LampoTheme theme;
 AddressCard(Context c,LampoTheme theme,String title,String group,String icon,int ink,int state,String freshness,java.util.List<AddressPreview.Interval> intervals,Runnable open,Runnable actions){
  super(c);this.theme=theme;setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setPadding(d(12),d(12),d(12),d(12));setMinimumHeight(d(112));setBackground(theme.shape(PANEL,18));
  LinearLayout left=new LinearLayout(c);left.setOrientation(VERTICAL);addView(left,new LayoutParams(0,-2,1.05f));
  LinearLayout identity=new LinearLayout(c);identity.setGravity(Gravity.TOP);Glyph place=new Glyph(c,theme,icon,ink);identity.addView(place,new LayoutParams(d(34),d(36)));
  LinearLayout labels=new LinearLayout(c);labels.setOrientation(VERTICAL);LayoutParams lp=new LayoutParams(0,-2,1);lp.leftMargin=d(8);identity.addView(labels,lp);
  LinearLayout titleRow=new LinearLayout(c);titleRow.setGravity(Gravity.CENTER_VERTICAL);titleRow.addView(label(title,16,TEXT,true),new LayoutParams(0,-2,1));if("cached".equals(freshness)){TextView mark=label("!",12,AMBER,true);mark.setContentDescription("Графік не оновлено");mark.setPadding(d(3),0,0,0);titleRow.addView(mark);}labels.addView(titleRow);labels.addView(label("Підгрупа "+group,11,DIM,false));left.addView(identity,new LayoutParams(-1,-2));
  LinearLayout status=new LinearLayout(c);status.setGravity(Gravity.CENTER_VERTICAL);status.setBaselineAligned(false);int color=state==Schedule.ON?GREEN:state==Schedule.OFF?RED:state==Schedule.MAYBE?AMBER:DIM;Glyph zap=new Glyph(c,theme,state==Schedule.OFF?"zap-off":"zap",color);status.addView(zap,new LayoutParams(d(20),d(23)));
  String value="suspended".equals(freshness)||"cached-suspended".equals(freshness)?"екстрені":state==Schedule.ON?"є":state==Schedule.OFF?"немає":state==Schedule.MAYBE?"можливо":"невідомо";
  TextView pill=label(value,14,color,true);pill.setPadding(d(6),d(4),d(6),d(4));pill.setBackground(theme.shape(state==Schedule.ON?0xff23432d:state==Schedule.OFF?0xff53272b:0xff303137,8));LayoutParams sp=new LayoutParams(-2,-2);sp.leftMargin=d(4);status.addView(pill,sp);
  for(AddressPreview.Interval interval:intervals)if(interval.active&&interval.end<96){String until=interval.end<=48?Schedule.time(interval.end):Schedule.time(interval.end-48)+" завтра";TextView limit=label("до "+until,11,DIM,false);LayoutParams up=new LayoutParams(0,-2,1);up.leftMargin=d(5);status.addView(limit,up);break;}
  LayoutParams st=new LayoutParams(-1,-2);st.topMargin=d(12);left.addView(status,st);if("cached-suspended".equals(freshness))left.addView(label("Не підтверджено",11,AMBER,false));
  View divider=new View(c);divider.setBackgroundColor(theme.surface(0xff3a3b42));LayoutParams dp=new LayoutParams(d(1),d(86));dp.leftMargin=d(8);dp.rightMargin=d(8);addView(divider,dp);
  LinearLayout right=new LinearLayout(c);right.setOrientation(VERTICAL);addView(right,new LayoutParams(0,-2,1f));
  if(intervals.isEmpty())right.addView(label("cached-suspended".equals(freshness)?"Актуальність невідома":"suspended".equals(freshness)?"Графіки не діють":"stale".equals(freshness)?"Графік застарів":"Немає даних",12,DIM,false));
  for(AddressPreview.Interval interval:intervals){LinearLayout line=new LinearLayout(c);line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(d(6),d(5),d(5),d(5));line.setMinimumHeight(d(32));GradientDrawable bg=theme.shape(0xff292b32,9);if(interval.active)bg.setStroke(d(1.5f),theme.accent());line.setBackground(bg);
   int s=interval.state;int col=s==Schedule.ON?GREEN:s==Schedule.OFF?RED:s==Schedule.MAYBE?AMBER:DIM;line.addView(new Glyph(c,theme,s==Schedule.OFF?"zap-off":"zap",col),new LayoutParams(d(17),d(20)));
   TextView time=label(ScheduleWindow.range(interval.start,interval.end),12,TEXT,false);LayoutParams tp=new LayoutParams(0,-2,1);tp.leftMargin=d(4);line.addView(time,tp);LayoutParams rp=new LayoutParams(-1,-2);rp.topMargin=right.getChildCount()==0?0:d(4);right.addView(line,rp);
   line.setContentDescription(Schedule.name(s)+", "+time.getText()+(interval.active?", поточний інтервал":""));
  }
  setContentDescription(title+", підгрупа "+group+", "+Schedule.name(state)+("cached".equals(freshness)?", графік не оновлено":"")+", відкрити графік");setFocusable(true);setOnClickListener(v->open.run());setOnLongClickListener(v->{actions.run();return true;});
 }
 private int d(float n){return theme.dp(n);}
 private TextView label(String value,int size,int color,boolean bold){TextView t=new TextView(getContext());t.setText(value);t.setTextSize(size+(theme.simpleHome()?2:0));t.setTextColor(theme.fg(color));if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
}

