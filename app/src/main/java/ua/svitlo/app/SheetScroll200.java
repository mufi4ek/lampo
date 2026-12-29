package ua.svitlo.app;

import android.app.Dialog;
import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ScrollView;

/** Tall sheets expand as a window before their content starts scrolling. */
final class SheetScroll200 extends ScrollView {
 private final Dialog dialog;
 private final int slop;
 private float downX,downY;
 private boolean expanded,expandGesture;
 SheetScroll200(Context context,Dialog dialog){
  super(context);this.dialog=dialog;slop=ViewConfiguration.get(context).getScaledTouchSlop();
 }
 @Override protected void onMeasure(int w,int h){
  int available=MeasureSpec.getSize(h);
  if(!expanded){
   int limit=(int)(getResources().getDisplayMetrics().heightPixels*.87f);
   super.onMeasure(w,MeasureSpec.makeMeasureSpec(available>0?Math.min(limit,available):limit,MeasureSpec.AT_MOST));
  }else super.onMeasure(w,h);
 }
 private boolean canExpand(){return !expanded&&getChildCount()>0&&getChildAt(0).getMeasuredHeight()>getHeight();}
 private void expand(){
  expanded=true;Window window=dialog.getWindow();
  if(window!=null)window.setLayout(window.getAttributes().width,WindowManager.LayoutParams.MATCH_PARENT);
  requestLayout();
 }
 @Override public boolean dispatchTouchEvent(MotionEvent event){
  int action=event.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){downX=event.getX();downY=event.getY();expandGesture=false;}
  if(action==MotionEvent.ACTION_MOVE&&!expandGesture&&canExpand()&&downY-event.getY()>slop&&Math.abs(downX-event.getX())<Math.abs(downY-event.getY())){
   MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
   expandGesture=true;expand();return true;
  }
  if(expandGesture){if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)expandGesture=false;return true;}
  return super.dispatchTouchEvent(event);
 }
}
