package ua.svitlo.app;
final class RenderNavigationState {
 int tab=-1,address=-2;
 boolean overview;
 private final int[] offsets=new int[4];
 private int overviewOffset;
 static final class Transition {
  final boolean tabChanged,addressChanged,overviewChanged;
  final int offset;
  Transition(boolean t,boolean a,boolean o,int y){tabChanged=t;addressChanged=a;overviewChanged=o;offset=y;}
 }
 Transition prepare(int nextTab,int nextAddress,boolean nextOverview,boolean newShell,Integer scroll){
  boolean t=tab!=nextTab,a=address!=nextAddress&&nextTab==0,o=!newShell&&!t&&nextTab==0&&overview!=nextOverview;
  if(o&&overview&&scroll!=null)overviewOffset=scroll;
  if(t&&tab>=0&&scroll!=null)offsets[tab]=scroll;
  int y=scroll==null?0:o?(nextOverview?overviewOffset:0):t?offsets[nextTab]:a?0:scroll;
  return new Transition(t,a,o,y);
 }
}
