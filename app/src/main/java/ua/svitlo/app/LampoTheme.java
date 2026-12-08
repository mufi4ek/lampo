package ua.svitlo.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;

/** Theme resolution shared by Activity and independently rendered views. */
final class LampoTheme {
 static final int BG=0xff101114,PANEL=0xff202126,TEXT=0xfff7f7f9,DIM=0xffafb0b9,GREEN=0xff70ef8e,RED=0xffff777c,AMBER=0xffffd45e;
 private final Context context;
 private final SharedPreferences prefs;
 LampoTheme(Context context,SharedPreferences prefs){this.context=context;this.prefs=prefs;}
 boolean light(){String theme=prefs==null?"dark":prefs.getString("theme","dark");return "light".equals(theme)||("system".equals(theme)&&(context.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=android.content.res.Configuration.UI_MODE_NIGHT_YES);}
 int accent(){return prefs==null?AMBER:prefs.getInt("accent",AMBER);}
 int fg(int c){if(c==AMBER)c=accent();if(!light())return c;if(c==TEXT)return 0xff191b20;if(c==DIM)return 0xff555961;if(c==GREEN)return 0xff146535;if(c==RED)return 0xffa52a38;if(c==BG)return BG;if(c==accent()||c==AMBER)return 0xff795711;int r=(c>>16)&255,g=(c>>8)&255,b=c&255;if(r+g+b>450)return android.graphics.Color.rgb(r*55/100,g*55/100,b*55/100);return c;}
 int surface(int c){if(c==AMBER)return accent();String theme=prefs==null?"dark":prefs.getString("theme","dark");if("amoled".equals(theme)&&(c==BG||c==PANEL))return c==BG?0xff000000:0xff151619;if(!light())return c;if(c==BG)return 0xfff2f3f5;if(c==PANEL)return 0xffffffff;int r=(c>>16)&255,g=(c>>8)&255,b=c&255;if(Math.max(r,Math.max(g,b))<110)return android.graphics.Color.rgb(220+r/4,220+g/4,220+b/4);return c;}
 int dp(float v){return Math.round(v*context.getResources().getDisplayMetrics().density);}
 boolean glass(){return prefs!=null&&prefs.getBoolean("glassEffectBeta",false)&&!simpleHome()&&!Reliability.saver(context);}
 GradientDrawable glassSurface(int r){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,light()?new int[]{0xeaffffff,0xb4e5edf5,0xd9ffffff}:new int[]{0xe0384d61,0xb7192939,0xd62e3545});d.setCornerRadius(dp(r));d.setStroke(dp(1),light()?0xb9ffffff:0x967b9bb3);return d;}
 GradientDrawable shape(int c,int r){if(glass()&&(c==PANEL||c==0xff292b32||c==0xff303137))return glassSurface(r);GradientDrawable d=new GradientDrawable();d.setColor(surface(c));d.setCornerRadius(dp(r));return d;}
 String homeMode(){return prefs==null?"compact":prefs.getString("homeMode","compact");}
 boolean simpleHome(){return "simple".equals(homeMode());}
 int scheduleInk(int state){return state==Schedule.ON?(light()?0xff207744:GREEN):state==Schedule.OFF?(light()?0xffb53b48:RED):state==Schedule.MAYBE?(light()?0xff986e14:0xffffd45e):(light()?0xff969aa4:0xff646771);}
}
