package ua.svitlo.app;

import android.content.Context;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.Random;
import java.util.function.BooleanSupplier;
import static ua.svitlo.app.LampoTheme.*;

/** Reusable custom views, independent of Activity lifecycle ownership. */
final class LampoViews {
 static final class Snow extends View {
  private final LampoTheme theme;
  private final BooleanSupplier enabled,foreground; private final long epoch;
  final android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  final float[] x=new float[64],y=new float[64],speed=new float[64],radius=new float[64],phase=new float[64];
  Snow(Context context,LampoTheme theme,BooleanSupplier enabled,BooleanSupplier foreground,long epoch){super(context);this.theme=theme;this.enabled=enabled;this.foreground=foreground;this.epoch=epoch;setWillNotDraw(false);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);setClickable(false);setFocusable(false);Random rand=new Random(3719);for(int i=0;i<x.length;i++){x[i]=rand.nextFloat();y[i]=rand.nextFloat();speed[i]=16+rand.nextFloat()*32;radius[i]=1.1f+rand.nextFloat()*1.4f;phase[i]=rand.nextFloat()*6.28318f;}}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);if(!enabled.getAsBoolean()||getWidth()<1||getHeight()<1)return;
   boolean animated=foreground.getAsBoolean()&&Motion.enabled(getContext());double t=animated?(SystemClock.uptimeMillis()-epoch)/1000.0:0;float w=getWidth(),h=getHeight(),density=getResources().getDisplayMetrics().density;
   p.setColor(theme.light()?0xff7993ad:0xfff1f5ff);for(int i=0;i<(animated?x.length:18);i++){double yy=(y[i]*h+t*speed[i]*density)%(h+24*density)-12*density;double xx=x[i]*w+Math.sin(t*(.25+i%4*.07)+phase[i])*(6+i%5*3)*density;p.setAlpha(90+i%6*22);c.drawCircle((float)xx,(float)yy,radius[i]*density,p);}
   if(animated&&isAttachedToWindow()&&isShown()&&getWindowVisibility()==View.VISIBLE)postInvalidateDelayed(33);
  }
  @Override protected void onAttachedToWindow(){super.onAttachedToWindow();invalidate();}
  @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);invalidate();}
  @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(visibility==View.VISIBLE)invalidate();}
  @Override protected void onVisibilityChanged(View changed,int visibility){super.onVisibilityChanged(changed,visibility);if(visibility==View.VISIBLE)invalidate();}
 }

 static final class Garland extends View {
  private final LampoTheme theme;
 final android.graphics.Paint p=new android.graphics.Paint(3);final int[] inks={0xffff737c,0xffffd45e,0xff70ef8e,0xff79baff};
 Garland(Context context,LampoTheme theme){super(context);this.theme=theme;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
 @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float w=getWidth();android.graphics.Path wire=new android.graphics.Path();wire.moveTo(0,theme.dp(3));wire.quadTo(w/2,theme.dp(21),w,theme.dp(3));p.setColor(0xff46574d);p.setStrokeWidth(theme.dp(1));p.setStyle(android.graphics.Paint.Style.STROKE);c.drawPath(wire,p);p.setStyle(android.graphics.Paint.Style.FILL);for(int i=0;i<15;i++){float t=(i+.5f)/15f,x=w*t,y=theme.dp(3+36*t*(1-t));p.setColor(0xff4b5752);c.drawRoundRect(x-theme.dp(2),y,x+theme.dp(2),y+theme.dp(4),theme.dp(1),theme.dp(1),p);p.setColor(inks[i%4]);p.setAlpha(30);c.drawCircle(x,y+theme.dp(7),theme.dp(6),p);p.setAlpha(255);c.drawOval(x-theme.dp(3),y+theme.dp(3),x+theme.dp(3),y+theme.dp(10),p);}}
 }

 static final class Glyph extends View{
  void interactive(){setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);}
  private final LampoTheme theme;
  final String kind;int ink;final android.graphics.Paint p=new android.graphics.Paint(3);
  Glyph(Context context,LampoTheme theme,String kind,int ink){super(context);this.theme=theme;this.kind=kind;this.ink=ink;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
  void line(android.graphics.Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
  void path(android.graphics.Canvas c,float... a){android.graphics.Path q=new android.graphics.Path();q.moveTo(a[0],a[1]);for(int i=2;i<a.length;i+=2)q.lineTo(a[i],a[i+1]);c.drawPath(q,p);}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float z=Math.min(getWidth(),getHeight())/48f;c.save();c.translate((getWidth()-48*z)/2,(getHeight()-48*z)/2);c.scale(z,z);p.setColor(theme.fg(ink));p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(2.8f);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
   switch(kind){
    case "bulb":case "off":{android.graphics.Path q=new android.graphics.Path();q.moveTo(17,33);q.cubicTo(17,26,10,26,10,17);q.cubicTo(10,0,38,0,38,17);q.cubicTo(38,26,31,26,31,33);q.close();c.drawPath(q,p);line(c,18,38,30,38);line(c,20,43,28,43);if(kind.equals("off")){p.setStrokeWidth(4);line(c,7,39,41,5);}else{line(c,24,1,24,3);line(c,3,17,5,17);line(c,43,17,45,17);line(c,7,5,9,7);line(c,39,5,41,3);}break;}
    case "info":c.drawCircle(24,24,17,p);line(c,24,22,24,33);c.drawCircle(24,15,1,p);break;
    case "bell":{android.graphics.Path q=new android.graphics.Path();q.moveTo(8,33);q.lineTo(12,27);q.lineTo(12,18);q.cubicTo(12,3,36,3,36,18);q.lineTo(36,27);q.lineTo(40,33);q.close();c.drawPath(q,p);c.drawArc(19,33,29,42,0,180,false,p);break;}
    case "pin":{android.graphics.Path q=new android.graphics.Path();q.moveTo(24,43);q.cubicTo(18,34,9,26,9,18);q.cubicTo(9,-1,39,-1,39,18);q.cubicTo(39,26,30,34,24,43);q.close();c.drawPath(q,p);c.drawCircle(24,18,6,p);break;}
    case "home":path(c,5,22,24,6,43,22);path(c,10,19,10,42,38,42,38,19);path(c,20,42,20,29,28,29,28,42);break;
    case "work":c.drawRoundRect(5,15,43,40,4,4,p);c.drawRoundRect(16,7,32,15,3,3,p);line(c,5,25,43,25);c.drawRoundRect(20,22,28,28,1,1,p);break;
    case "village":path(c,3,22,15,11,27,22);path(c,7,20,7,40,23,40,23,20);path(c,14,40,14,30,19,30,19,40);path(c,25,19,35,7,45,19);path(c,28,18,28,40,42,40,42,18);line(c,34,26,37,26);break;
    case "person":c.drawCircle(24,12,8,p);c.drawRoundRect(8,25,40,43,9,9,p);break;
    case "hospital":c.drawRoundRect(7,7,41,41,6,6,p);path(c,20,13,28,13,28,20,35,20,35,28,28,28,28,35,20,35,20,28,13,28,13,20,20,20,20,13);break;
    case "dog":{c.drawRoundRect(13,10,35,37,9,9,p);c.drawOval(5,8,15,28,p);c.drawOval(33,8,43,28,p);c.drawCircle(19,21,1,p);c.drawCircle(29,21,1,p);c.drawOval(21,26,27,30,p);line(c,24,30,24,33);break;}
    case "cat":{path(c,9,23,8,6,20,14,28,14,40,6,39,23);c.drawArc(9,13,39,40,0,180,false,p);c.drawCircle(18,25,1,p);c.drawCircle(30,25,1,p);path(c,21,29,24,32,27,29);line(c,4,27,13,29);line(c,35,29,44,27);line(c,4,34,13,33);line(c,35,33,44,34);break;}
    case "shop":path(c,7,21,11,7,37,7,41,21);c.drawRoundRect(7,19,41,26,3,3,p);path(c,10,26,10,42,38,42,38,26);path(c,20,42,20,31,28,31,28,42);line(c,19,7,17,19);line(c,29,7,31,19);break;
    case "heart":{android.graphics.Path q=new android.graphics.Path();q.moveTo(24,42);q.cubicTo(20,37,4,26,4,16);q.cubicTo(4,4,19,3,24,14);q.cubicTo(29,3,44,4,44,16);q.cubicTo(44,26,28,37,24,42);q.close();c.drawPath(q,p);break;}
    case "family":c.drawCircle(12,13,5,p);c.drawCircle(36,13,5,p);c.drawCircle(24,23,4,p);path(c,3,36,3,28,8,22,16,22,19,27);path(c,45,36,45,28,40,22,32,22,29,27);path(c,15,42,15,34,20,30,28,30,33,34,33,42);break;
    case "school":path(c,4,18,24,7,44,18,24,29,4,18);path(c,12,24,12,35,24,41,36,35,36,24);line(c,44,18,44,34);break;
    case "car":c.drawRoundRect(5,21,43,36,5,5,p);path(c,10,21,15,10,33,10,38,21);c.drawCircle(13,38,4,p);c.drawCircle(35,38,4,p);line(c,10,27,15,27);line(c,33,27,38,27);break;
    case "star":path(c,24,4,30,17,44,19,34,29,36,43,24,36,12,43,14,29,4,19,18,17,24,4);break;
    case "bookmark":path(c,13,6,35,6,35,42,24,34,13,42,13,6);break;
    case "pushpin":{c.save();c.rotate(40,24,24);path(c,15,5,33,5,33,9,29,12,29,24,35,29,35,32,13,32,13,29,19,24,19,12,15,9,15,5);line(c,24,32,24,45);c.restore();break;}
    case "swap":path(c,6,16,39,16,31,8);path(c,39,32,6,32,14,40);break;
    case "chart":path(c,8,8,8,40,43,40);path(c,13,31,22,23,29,27,40,12);break;
    case "settings":{android.graphics.Path gear=new android.graphics.Path();for(int n=0;n<8;n++){double a=n*Math.PI/4;for(int j=0;j<4;j++){double q=a+(j-1.5)*Math.PI/19;float r=(j==1||j==2)?20:15;float x=24+(float)(r*Math.cos(q)),y=24+(float)(r*Math.sin(q));if(n==0&&j==0)gear.moveTo(x,y);else gear.lineTo(x,y);}}gear.close();c.drawPath(gear,p);c.drawCircle(24,24,7,p);break;}
    case "calendar":c.drawRoundRect(5,9,43,43,5,5,p);line(c,5,19,43,19);line(c,15,4,15,14);line(c,33,4,33,14);line(c,14,28,18,28);line(c,27,28,31,28);line(c,14,35,18,35);line(c,27,35,31,35);break;
    case "clock":c.drawCircle(24,24,18,p);path(c,24,12,24,24,32,29);break;
    case "zap":case "zap-off":path(c,27,4,9,27,23,27,20,44,39,20,25,20,27,4);if(kind.equals("zap-off")){p.setStrokeWidth(3.6f);line(c,7,42,41,6);}break;
    case "telegram":path(c,4,19,43,5,35,42,23,30,16,37,14,25,4,19);path(c,14,25,36,12,23,30);break;
    case "globe":c.drawCircle(24,24,19,p);c.drawOval(15,5,33,43,p);line(c,5,24,43,24);line(c,9,14,39,14);line(c,9,34,39,34);break;
    case "layers":path(c,5,17,24,6,43,17,24,28,5,17);path(c,5,25,24,36,43,25);path(c,5,33,24,44,43,33);break;
    case "phone":c.drawRoundRect(13,4,35,44,4,4,p);line(c,20,10,28,10);line(c,22,38,26,38);break;
    case "cloud":{android.graphics.Path q=new android.graphics.Path();q.moveTo(11,35);q.cubicTo(0,35,2,20,12,19);q.cubicTo(12,5,31,3,36,17);q.cubicTo(51,17,49,35,37,35);q.close();c.drawPath(q,p);path(c,16,25,22,31,32,21);break;}
    case "edit":path(c,8,33,8,40,15,40,40,15,33,8,8,33);line(c,28,13,35,20);line(c,8,33,15,40);break;
    case "battery":{
     c.drawRoundRect(4,13,44,42,4,4,p);
     android.graphics.Path left=new android.graphics.Path();left.moveTo(10,9);left.lineTo(10,6);left.quadTo(10,4,12,4);left.lineTo(17,4);left.quadTo(19,4,19,6);left.lineTo(19,9);c.drawPath(left,p);
     android.graphics.Path right=new android.graphics.Path();right.moveTo(29,9);right.lineTo(29,6);right.quadTo(29,4,31,4);right.lineTo(36,4);right.quadTo(38,4,38,6);right.lineTo(38,9);c.drawPath(right,p);
     line(c,10,27,19,27);line(c,29,27,38,27);line(c,33.5f,22.5f,33.5f,31.5f);break;
    }
    case "plus":p.setStrokeWidth(3.3f);line(c,24,12,24,36);line(c,12,24,36,24);break;
    case "share":c.drawCircle(11,24,5,p);c.drawCircle(37,10,5,p);c.drawCircle(37,38,5,p);line(c,16,22,32,12);line(c,16,26,32,36);break;
    case "trash":path(c,13,15,15,42,33,42,35,15);line(c,8,12,40,12);path(c,18,12,18,6,30,6,30,12);line(c,21,21,21,34);line(c,27,21,27,34);break;
    case "refresh":c.drawArc(8,8,40,40,35,300,false,p);path(c,40,9,40,23,27,23);break;
    case "dot":p.setStyle(android.graphics.Paint.Style.FILL);c.drawCircle(24,24,9,p);break;
   }c.restore();
  }
 }

 static final class Toggle extends CompoundButton {
  private final LampoTheme theme;
  final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  private float checkedFraction;private android.animation.ValueAnimator toggleMotion;private final android.animation.ArgbEvaluator toggleColors=new android.animation.ArgbEvaluator();
  Toggle(Context context,LampoTheme theme,String label,boolean value){super(context);this.theme=theme;setButtonDrawable((android.graphics.drawable.Drawable)null);setBackground(theme.shape(PANEL,14));setText(label);setTextColor(theme.fg(TEXT));setTextSize(theme.simpleHome()?16:14);setPadding(theme.dp(14),theme.dp(8),theme.dp(76),theme.dp(8));setMinHeight(theme.dp(56));setGravity(Gravity.CENTER_VERTICAL|Gravity.START);setClickable(true);setFocusable(true);setChecked(value);}
  @Override public CharSequence getAccessibilityClassName(){return "android.widget.Switch";}
  @Override public void setChecked(boolean checked){boolean changed=checked!=isChecked();super.setChecked(checked);if(android.os.Build.VERSION.SDK_INT>=30)setStateDescription(checked?"Увімкнено":"Вимкнено");if(toggleMotion!=null)toggleMotion.cancel();float target=checked?1f:0f;if(changed&&isAttachedToWindow()&&Motion.enabled(getContext())){toggleMotion=android.animation.ValueAnimator.ofFloat(checkedFraction,target);toggleMotion.setDuration(240);toggleMotion.setInterpolator(new android.view.animation.DecelerateInterpolator());toggleMotion.addUpdateListener(a->{checkedFraction=(Float)a.getAnimatedValue();invalidate();});toggleMotion.start();}else {checkedFraction=target;invalidate();}}
  @Override protected void onDetachedFromWindow(){if(toggleMotion!=null)toggleMotion.cancel();checkedFraction=isChecked()?1:0;super.onDetachedFromWindow();}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float right=getWidth()-theme.dp(12),left=right-theme.dp(52),top=(getHeight()-theme.dp(30))/2f,r=theme.dp(15);int off=theme.light()?0xffc6c7cc:0xff55565b;paint.setStyle(android.graphics.Paint.Style.FILL);paint.setColor((Integer)toggleColors.evaluate(checkedFraction,off,theme.accent()==AMBER?0xffff9c25:theme.accent()));paint.setAlpha(isEnabled()?255:110);c.drawRoundRect(left,top,right,top+theme.dp(30),r,r,paint);if(checkedFraction<1f){paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(theme.dp(1.5f));paint.setColor(0xff98999e);paint.setAlpha((int)(255*(1-checkedFraction)));c.drawRoundRect(left,top,right,top+theme.dp(30),r,r,paint);}paint.setStyle(android.graphics.Paint.Style.FILL);float x=left+theme.dp(15)+theme.dp(22)*checkedFraction;paint.setColor((Integer)toggleColors.evaluate(checkedFraction,0xffa6a7ac,0xffffffff));paint.setAlpha(isEnabled()?255:130);c.drawCircle(x,top+r,theme.dp(11.5f),paint);}
 }

 static final class IntervalTimeline extends LinearLayout{
  private final LampoTheme theme;
  final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  IntervalTimeline(Context context,LampoTheme theme){super(context);this.theme=theme;setOrientation(VERTICAL);setWillNotDraw(false);setClipChildren(false);}
  void addInterval(View item){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.leftMargin=theme.dp(24);p.topMargin=getChildCount()==0?0:theme.dp(6);addView(item,p);}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);if(getChildCount()==0)return;float x=theme.dp(8);View first=getChildAt(0),last=getChildAt(getChildCount()-1);float y1=(first.getTop()+first.getBottom())/2f,y2=(last.getTop()+last.getBottom())/2f;paint.setStyle(android.graphics.Paint.Style.FILL);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeWidth(theme.dp(2));paint.setColor(theme.light()?0xffd2d4d9:0xff45464e);c.drawLine(x,y1,x,y2,paint);
   for(int k=0;k<getChildCount();k++){View row=getChildAt(k);Object tag=row.getTag();if(!(tag instanceof Integer))continue;float y=(row.getTop()+row.getBottom())/2f;paint.setColor(theme.surface(PANEL));c.drawCircle(x,y,theme.dp(7),paint);paint.setColor(theme.scheduleInk((Integer)tag));c.drawCircle(x,y,theme.dp(4),paint);}
  }
 }
 private LampoViews() {}
}
