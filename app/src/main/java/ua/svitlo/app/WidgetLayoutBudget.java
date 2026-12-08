package ua.svitlo.app;
final class WidgetLayoutBudget {
 final boolean header,actions,totals,freshness; final int rows;
 WidgetLayoutBudget(int width,int height,float scale,boolean wide){
  int h=Math.max(0,height-12);float f=Math.max(1f,scale);
  int head=Math.round(19*f),status=Math.round(39*f),row=Math.round(24*f);
  header=h>=head+status;int available=wide?h:h-status-(header?head:0)-4;
  actions=width>=110&&available>=3*row+34&&height>=155;
  totals=!wide&&width>=175&&available>=(actions?34:0)+4*row+18&&height>=220;
  freshness=!wide&&available>=(actions?34:0)+(totals?18:0)+3*row+15&&height>=175;
  int remaining=available-(actions?34:0)-(totals?18:0)-(freshness?15:0);
  rows=width<95||height<90?0:Math.max(0,Math.min(wide?3:height>=220?5:3,remaining/row));
 }
}
