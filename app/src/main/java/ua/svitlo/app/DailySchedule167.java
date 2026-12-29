package ua.svitlo.app;
import java.util.*;
/** Keep published schedule runs separate from recent known changes. */
final class DailySchedule167 {
 static List<int[]> runs(int[] cells){if(cells.length!=48)throw new IllegalArgumentException();List<int[]> out=new ArrayList<>();for(int i=0;i<48;){int j=i+1;while(j<48&&cells[j]==cells[i])j++;out.add(new int[]{i,j,cells[i]});i=j;}return out;}
 static List<int[]> changes(int[] previous,int[] current){if(previous.length!=48||current.length!=48)throw new IllegalArgumentException();List<int[]> out=new ArrayList<>();for(int i=0;i<48;){int a=previous[i],b=current[i];if(a==Schedule.UNKNOWN||b==Schedule.UNKNOWN||a==b){i++;continue;}int j=i+1;while(j<48&&previous[j]==a&&current[j]==b)j++;out.add(new int[]{i,j,a,b});i=j;}return out;}
 private DailySchedule167(){}
}
