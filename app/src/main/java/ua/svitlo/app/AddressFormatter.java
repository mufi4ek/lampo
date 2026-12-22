package ua.svitlo.app;

import java.util.*;
import org.json.JSONObject;

final class AddressFormatter {
 private AddressFormatter() {}
 static String placeDetail(JSONObject a){return a.optString("address")+" · "+a.optString("group").replace("GPV","");}
}
