package ua.svitlo.app;

import android.animation.*;
import android.content.Context;
import android.app.Dialog;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.transition.*;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;

final class Motion {
 static boolean enabled(Context c){return ValueAnimator.areAnimatorsEnabled()&&!Reliability.saver(c)&&!Alerts.settings(c).getString("homeMode","compact").equals("simple");}
 private static final android.view.animation.Interpolator NAVIGATION=new android.view.animation.PathInterpolator(.22f,0f,.18f,1f);
 static android.view.animation.Interpolator navigationCurve(){return NAVIGATION;}
 static void enter(View v,float offset){v.animate().cancel();if(!enabled(v.getContext())){v.setAlpha(1);v.setTranslationY(0);return;}v.setAlpha(.93f);v.setTranslationY(offset);v.animate().alpha(1).translationY(0).setDuration(240).setInterpolator(navigationCurve()).start();}
 // Animate only the day content, never the page, tabs or scroll container.
 static void scheduleDay(View content,boolean tomorrow){
  content.animate().withEndAction(null).cancel();
  content.setTranslationX(0f);content.setAlpha(1f);
  if(!enabled(content.getContext()))return;
  float offset=24f*content.getResources().getDisplayMetrics().density;
  content.setTranslationX(tomorrow?offset:-offset);content.setAlpha(.55f);
  content.animate().translationX(0f).alpha(1f).setDuration(260).setInterpolator(navigationCurve()).start();
 }
 static void refresh(View v){if(!enabled(v.getContext()))return;v.animate().cancel();v.setAlpha(.96f);v.animate().alpha(1f).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();}
 static void expand(ViewGroup root){if(!enabled(root.getContext())||!root.isLaidOut())return;TransitionSet t=new TransitionSet().setOrdering(TransitionSet.ORDERING_TOGETHER);t.addTransition(new ChangeBounds());t.addTransition(new Fade());t.setDuration(240);t.setInterpolator(new DecelerateInterpolator(1.5f));TransitionManager.beginDelayedTransition(root,t);}
 private static final Object SHEET_HANDLE=new Object();
 static void sheetDrag(View handle,Dialog dialog){
  handle.setTag(SHEET_HANDLE);handle.setClickable(true);handle.setFocusable(true);handle.setContentDescription("Потягни вниз, щоб закрити");
  handle.setOnClickListener(v->dialog.dismiss());
  handle.setOnTouchListener(new View.OnTouchListener(){
   float startY,startX;boolean dragging;int pointer=-1;VelocityTracker velocity;
   final int slop=ViewConfiguration.get(handle.getContext()).getScaledTouchSlop();
   float dp(float value){return value*handle.getResources().getDisplayMetrics().density;}
   void releaseTracker(){if(velocity!=null){velocity.recycle();velocity=null;}pointer=-1;}
   void settle(View content){if(enabled(handle.getContext()))content.animate().translationY(0).setDuration(220).setInterpolator(navigationCurve()).start();else content.setTranslationY(0);}
   @Override public boolean onTouch(View v,MotionEvent e){
    Window window=dialog.getWindow();if(window==null)return false;View content=window.getDecorView().findViewById(android.R.id.content);if(content==null)return false;
    switch(e.getActionMasked()){
     case MotionEvent.ACTION_DOWN:
      content.animate().cancel();content.setTranslationY(0);releaseTracker();pointer=e.getPointerId(0);startY=e.getRawY();startX=e.getRawX();dragging=false;velocity=VelocityTracker.obtain();velocity.addMovement(e);v.getParent().requestDisallowInterceptTouchEvent(true);return true;
     case MotionEvent.ACTION_MOVE:
      if(pointer!=e.getPointerId(0)){releaseTracker();settle(content);return true;}if(velocity!=null)velocity.addMovement(e);
      float dy=e.getRawY()-startY,dx=e.getRawX()-startX;
      if(!dragging&&dy>slop&&dy>Math.abs(dx)*.8f)dragging=true;
      if(dragging)content.setTranslationY(Math.max(0,dy-slop));return true;
     case MotionEvent.ACTION_UP:
      float distance=content.getTranslationY(),speed=0;
      if(velocity!=null){velocity.addMovement(e);velocity.computeCurrentVelocity(1000);speed=velocity.getYVelocity(pointer);}
      boolean close=dragging&&(distance>Math.max(dp(72),content.getHeight()*.22f)||(distance>dp(32)&&speed>dp(850)));
      releaseTracker();v.getParent().requestDisallowInterceptTouchEvent(false);
      if(close){if(!enabled(handle.getContext())){dialog.dismiss();return true;}window.setWindowAnimations(0);content.animate().translationY(Math.max(content.getHeight(),distance+dp(24))).setDuration(200).setInterpolator(new android.view.animation.AccelerateInterpolator()).withEndAction(()->{if(dialog.isShowing())dialog.dismiss();}).start();}
      else settle(content);dragging=false;return true;
     case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_POINTER_UP:
      releaseTracker();dragging=false;v.getParent().requestDisallowInterceptTouchEvent(false);settle(content);return true;
     default:return true;
    }
   }
  });
 }
 static void press(View v){press(v,enabled(v.getContext()));}
 private static void press(View v,boolean animate){
  if(v.getTag()==SHEET_HANDLE)return;
  if((!v.isClickable()&&!v.isLongClickable())||v instanceof EditText||v instanceof ScrollView||v instanceof HorizontalScrollView)return;
  v.setHapticFeedbackEnabled(true);
  if(v.getForeground()==null){android.graphics.drawable.GradientDrawable mask=new android.graphics.drawable.GradientDrawable();mask.setColor(0xffffffff);mask.setCornerRadius(v.getResources().getDisplayMetrics().density*14);v.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x20ffffff),null,mask));}
  if(!animate){v.setStateListAnimator(null);v.setScaleX(1f);v.setScaleY(1f);return;}
  if(v.getStateListAnimator()!=null)return;
  StateListAnimator states=new StateListAnimator();states.addState(new int[]{android.R.attr.state_pressed,android.R.attr.state_enabled},scale(v,.955f,120));states.addState(new int[]{},scale(v,1f,260));v.setStateListAnimator(states);states.jumpToCurrentState();
 }
 private static Animator scale(View v,float scale,long time){ObjectAnimator a=ObjectAnimator.ofPropertyValuesHolder(v,PropertyValuesHolder.ofFloat(View.SCALE_X,scale),PropertyValuesHolder.ofFloat(View.SCALE_Y,scale));a.setDuration(time);a.setInterpolator(navigationCurve());return a;}
 static void wire(View v){wire(v,enabled(v.getContext()));}
 private static void wire(View v,boolean animate){press(v,animate);if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)wire(g.getChildAt(i),animate);}}
 private Motion(){}
}
