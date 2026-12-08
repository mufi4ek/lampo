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
 boolean translucent(){return glass()&&prefs.getBoolean("glassTransparent",true);}
 GradientDrawable glassSurface(int r){return gloss(PANEL,BG,r);}
 GradientDrawable gloss(int c,int end,int r){int base=surface(c),bottom=surface(end);GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{mix(base,0xffffffff,light()?.55f:.23f),mix(base,light()?0xffb3c8df:0xff3b5169,.35f),mix(bottom,base,.35f),mix(base,0xff7695b6,light()?.18f:.27f)});if(translucent()){int[] colors=d.getColors();for(int i=0;i<colors.length;i++)colors[i]=(colors[i]&0xffffff)|(i==0?0xd9000000:0xa8000000);d.setColors(colors);}d.setCornerRadius(dp(r));d.setStroke(dp(1),light()?0xffa9bacc:0xff8296ad);return d;}
 private int mix(int a,int b,float f){return android.graphics.Color.rgb(Math.round(android.graphics.Color.red(a)*(1-f)+android.graphics.Color.red(b)*f),Math.round(android.graphics.Color.green(a)*(1-f)+android.graphics.Color.green(b)*f),Math.round(android.graphics.Color.blue(a)*(1-f)+android.graphics.Color.blue(b)*f));}
 GradientDrawable shape(int c,int r){if(glass()&&(c==PANEL||c==0xff292b32||c==0xff303137||c==0xff34353b||c==0xff1b3629||c==0xff42252b||c==0xff3c3322||c==0xff393324))return gloss(c,c,r);GradientDrawable d=new GradientDrawable();d.setColor(surface(c));d.setCornerRadius(dp(r));return d;}
 String homeMode(){return prefs==null?"compact":prefs.getString("homeMode","compact");}
 boolean simpleHome(){return "simple".equals(homeMode());}
 int scheduleInk(int state){return state==Schedule.ON?(light()?0xff207744:GREEN):state==Schedule.OFF?(light()?0xffb53b48:RED):state==Schedule.MAYBE?(light()?0xff986e14:0xffffd45e):(light()?0xff969aa4:0xff646771);}
}
