package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class FormatterRefactorTest {
 @Test public void scheduleLabels() {
  assertEquals("0 год", ScheduleFormatter.hoursLabel(0));
  assertEquals("30 хв", ScheduleFormatter.hoursLabel(1));
  assertEquals("1 год 30 хв", ScheduleFormatter.hoursLabel(3));
  assertEquals("00:00", ScheduleFormatter.until(48));
  assertEquals("Є", ScheduleFormatter.shortState(Schedule.ON));
 }
 @Test public void weatherLabels() {
  assertEquals("Сніг", WeatherFormatter.condition150("snow"));
  assertEquals("Немає опису", WeatherFormatter.condition150(""));
  assertEquals("—", WeatherFormatter.temp150(null,"temperature"));
  assertEquals("22.12", WeatherFormatter.weatherDate121("2026-12-22"));
  assertEquals("", WeatherFormatter.weatherDate121("invalid"));
 }
}
