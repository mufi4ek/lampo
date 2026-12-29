package ua.svitlo.app;
final class WeatherCadence121 {
 static final long INTERVAL=12L*60*60*1000, RETRY=15L*60*1000;
 static boolean due(long now,long received){return received<=0||now<received||now-received>=INTERVAL;}
 static boolean retryAllowed(long now,long failed){return failed<=0||now<failed||now-failed>=RETRY;}
 private WeatherCadence121(){}
}
