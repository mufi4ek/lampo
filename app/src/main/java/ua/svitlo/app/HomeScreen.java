package ua.svitlo.app;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.LinearLayout;
import java.util.*;
final class HomeScreen {
 static final String[] HOME_DEFAULT={"today","community","planner125","sun150","stats150","others150","source"};
 private final Map<String,List<View>> homeParts=new LinkedHashMap<>();
 void clear(){homeParts.clear();}
 static List<String> blockOrder(SharedPreferences prefs){return blockOrder(prefs.getString("homeOrder",String.join(",",HOME_DEFAULT)));}
 static List<String> blockOrder(String saved){ArrayList<String> order=new ArrayList<>();for(String k:saved.split(","))if(Arrays.asList(HOME_DEFAULT).contains(k)&&!order.contains(k))order.add(k);for(String k:HOME_DEFAULT)if(!order.contains(k))order.add(k);order.remove("today");order.add(0,"today");return order;}
 void captureBlock(LinearLayout root,String id,int start){ArrayList<View> parts=new ArrayList<>();while(root.getChildCount()>start){View v=root.getChildAt(start);root.removeViewAt(start);parts.add(v);}homeParts.put(id,parts);}
 void applyHomeBlocks(LinearLayout root,SharedPreferences prefs,java.util.function.Consumer<View> addDefault){for(String id:blockOrder(prefs)){if(!HomeScreenState.visibleBlock(prefs,id)||(HomeScreenState.simpleHome(prefs)&&(id.equals("community")||id.equals("intervals"))))continue;List<View> views=homeParts.get(id);if(views==null)continue;for(View v:views){ViewGroup.LayoutParams p=v.getLayoutParams();if(p==null)addDefault.accept(v);else root.addView(v,p);}}}
}
