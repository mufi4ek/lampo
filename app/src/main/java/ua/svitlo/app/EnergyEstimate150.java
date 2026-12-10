package ua.svitlo.app;
final class EnergyEstimate150 {
 static double hours(double capacity,double watts,double charge,double efficiency){if(!Double.isFinite(capacity)||!Double.isFinite(watts)||!Double.isFinite(charge)||!Double.isFinite(efficiency)||capacity<=0||watts<=0||charge<0||charge>100||efficiency<=0||efficiency>100)return Double.NaN;double hours=capacity*(charge/100)*(efficiency/100)/watts;return Double.isFinite(hours)&&hours<=100000?hours:Double.NaN;}
 private EnergyEstimate150(){}
}
