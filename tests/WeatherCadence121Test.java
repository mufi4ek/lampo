package ua.svitlo.app;
public final class WeatherCadence121Test {
 public static void main(String[] args){
  long t=1000000000L;
  assert WeatherCadence121.due(t,0);
  assert !WeatherCadence121.due(t,t);
  assert !WeatherCadence121.due(t+WeatherCadence121.INTERVAL-1,t);
  assert WeatherCadence121.due(t+WeatherCadence121.INTERVAL,t);
  assert WeatherCadence121.due(t-1,t);
  assert !WeatherCadence121.retryAllowed(t+60000,t);
  assert WeatherCadence121.retryAllowed(t+WeatherCadence121.RETRY,t);
 }
}
