package ua.svitlo.app;
import org.json.*;
import java.util.*;
final class PlacesState {
 private PlacesState(){}
 static List<Integer> placeOrder(JSONArray addresses){List<Integer> order=new ArrayList<>();for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a!=null&&a.optBoolean("pinned",false))order.add(i);}for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a!=null&&!a.optBoolean("pinned",false))order.add(i);}return order;}
}
