package ua.svitlo.app;

import org.json.JSONObject;

/** One ordering policy for authenticated schedule responses and cached snapshots.
 *  An operational transition is separate from the schedule's publication time. */
final class OperationalOrder208 {
 private static final long FUTURE=300000L;
 private static final class Event {
  final long stamp,post,superseded;final String kind,source;
  Event(long stamp,long post,String kind,long superseded,String source){this.stamp=stamp;this.post=post;this.kind=kind;this.superseded=superseded;this.source=source;}
 }
 private static long millis(JSONObject o,String key,long now){
  Object v=o.opt(key);if(!(v instanceof Number))return 0;
  Number n=(Number)v;long seconds=n.longValue();
  if(seconds<=0||seconds>Long.MAX_VALUE/1000L||n.doubleValue()!=seconds)return 0;
  long ms=seconds*1000L;return ms<=now+FUTURE?ms:0;
 }
 private static Event event(JSONObject d,long now){
  if(d==null)return null;JSONObject e=d.optJSONObject("operationalEvent");if(e==null)return null;
  String region=d.optString("regionId"),kind=e.optString("kind"),scope=e.optString("scope");
  if(region.isEmpty()||!region.equals(e.optString("region")))return null;
  long stamp=millis(e,"publishedAt",now);Object raw=e.opt("postId");
  if(!(raw instanceof Number))return null;long post=((Number)raw).longValue();
  if(stamp==0||post<1||post>999999999999L||((Number)raw).doubleValue()!=post)return null;
  String source=e.optString("sourceId"),url=e.optString("url");
  if(!("notice:dtek".equals(source)&&("https://t.me/dtek_ua/"+post).equals(url)||
       "notice:koda".equals(source)&&"kyiv-region".equals(region)&&("https://koda.gov.ua/?p="+post).equals(url)))return null;
  long superseded=0;
  switch(kind){
   case "emergency":
    JSONObject n=d.optJSONObject("operationalNotice");
    if(!"region".equals(scope)||!"official".equals(d.optString("sourceOrigin"))||n==null||
       !"emergency".equals(n.optString("kind"))||!"region".equals(n.optString("scope"))||millis(n,"publishedAt",now)!=stamp)return null;
    break;
   case "restored":if(!"region".equals(scope))return null;break;
   case "uncertain":if(!"unknown".equals(scope))return null;break;
   case "superseded":
    superseded=millis(e,"supersededAt",now);
    if(!"region".equals(scope)||superseded<=stamp||Alerts.publication(d)<superseded)return null;
    break;
   default:return null;
  }
  return new Event(stamp,post,kind,superseded,source);
 }
 static boolean validMetadata(JSONObject d,long now){
  return d==null||!d.has("operationalEvent")||d.isNull("operationalEvent")||event(d,now)!=null;
 }
 /** Returns true for newer or equal snapshots; checked time breaks ties only. */
 static boolean prefer(JSONObject next,long checked,JSONObject old,long oldChecked,long now){
  long publication=Alerts.publication(next),prior=Alerts.publication(old);
  if(publication<=0||publication>now+FUTURE||!validMetadata(next,now))return false;
  if(old!=null&&!old.optString("regionId").isEmpty()&&!old.optString("regionId").equals(next.optString("regionId")))return false;
  Event a=event(next,now),b=event(old,now);
  if(a!=null&&b==null)return true;
  if(a==null&&b!=null)return false; // Never silently lose a server transition watermark.
  if(a!=null){
   if(a.stamp!=b.stamp)return a.stamp>b.stamp;
   if(!a.source.equals(b.source))return tie(a)>tie(b);
   if(a.post!=b.post)return a.post>b.post;
   if(!a.kind.equals(b.kind))return "emergency".equals(b.kind)&&"superseded".equals(a.kind)&&a.superseded>b.superseded;
   if(b.superseded!=a.superseded)return a.superseded>b.superseded;
  }
  return RefreshPolicy132.prefer(publication,checked,prior,oldChecked);
 }
 private static int tie(Event e){
  int k="superseded".equals(e.kind)?4:"emergency".equals(e.kind)?3:"uncertain".equals(e.kind)?2:1;
  return k*2+("notice:dtek".equals(e.source)?1:0);
 }
 private OperationalOrder208(){}
}
