package ua.svitlo.app;
final class EnergyEstimate150 {
 static double hours(double capacity,double watts,double charge,double efficiency){if(!Double.isFinite(capacity)||!Double.isFinite(watts)||!Double.isFinite(charge)||!Double.isFinite(efficiency)||capacity<=0||watts<=0||charge<0||charge>100||efficiency<=0||efficiency>100)return Double.NaN;double hours=capacity*(charge/100)*(efficiency/100)/watts;return Double.isFinite(hours)&&hours<=100000?hours:Double.NaN;}
 static double usable(double capacity,double charge,double efficiency){if(!Double.isFinite(capacity)||!Double.isFinite(charge)||!Double.isFinite(efficiency)||capacity<=0||charge<0||charge>100||efficiency<=0||efficiency>100)return Double.NaN;return capacity*(charge/100)*(efficiency/100);}
 static double wattHours(double ah,double voltage){if(!Double.isFinite(ah)||!Double.isFinite(voltage)||ah<=0||voltage<=0)return Double.NaN;double wh=ah*voltage;return Double.isFinite(wh)?wh:Double.NaN;}
 static String runtimeLabel(double hours){
  if(!Double.isFinite(hours)||hours<0||hours>100000)return "—";
  long mins=(long)Math.floor(hours*60);
  return mins==0&&hours>0?"Менше 1 хв":mins/60+" год "+mins%60+" хв";
 }
 private EnergyEstimate150(){}
}
