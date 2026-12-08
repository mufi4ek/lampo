package ua.svitlo.app;

import android.animation.*;
import android.content.Context;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.transition.*;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;

final class Motion {
 static boolean enabled(Context c){return ValueAnimator.areAnimatorsEnabled()&&!Reliability.saver(c)&&!Alerts.settings(c).getString("homeMode","compact").equals("simple");}
 static void enter(View v,float offset){v.animate().cancel();if(!enabled(v.getContext())){v.setAlpha(1);v.setTranslationY(0);return;}v.setAlpha(.65f);v.setTranslationY(offset);v.animate().alpha(1).translationY(0).setDuration(190).setInterpolator(new DecelerateInterpolator(1.5f)).start();}
 static void expand(ViewGroup root){if(!enabled(root.getContext())||!root.isLaidOut())return;TransitionSet t=new TransitionSet().setOrdering(TransitionSet.ORDERING_TOGETHER);t.addTransition(new ChangeBounds());t.addTransition(new Fade());t.setDuration(200);t.setInterpolator(new DecelerateInterpolator(1.5f));TransitionManager.beginDelayedTransition(root,t);}
 static void press(View v){
  if(!v.isClickable()||v instanceof EditText||v instanceof ScrollView||v instanceof HorizontalScrollView)return;
  if(!enabled(v.getContext())){v.setStateListAnimator(null);v.setScaleX(1f);v.setScaleY(1f);return;}
  StateListAnimator states=new StateListAnimator();states.addState(new int[]{android.R.attr.state_pressed,android.R.attr.state_enabled},scale(v,.98f,90));states.addState(new int[]{},scale(v,1f,145));v.setStateListAnimator(states);
 }
 private static Animator scale(View v,float scale,long time){ObjectAnimator a=ObjectAnimator.ofPropertyValuesHolder(v,PropertyValuesHolder.ofFloat(View.SCALE_X,scale),PropertyValuesHolder.ofFloat(View.SCALE_Y,scale));a.setDuration(time);a.setInterpolator(new DecelerateInterpolator(1.5f));return a;}
 static void wire(View v){press(v);if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)wire(g.getChildAt(i));}}
 private Motion(){}
}
