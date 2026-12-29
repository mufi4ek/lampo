package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class StatusRows199Test {
 @Test public void timePrecedesStatus(){
  assertEquals("01:00–02:30  ·  Є світло",StatusRows199.row(2,5,Schedule.ON));
  assertEquals("23:00–24:00  ·  Немає світла",StatusRows199.row(46,48,Schedule.OFF));
  assertEquals("00:00–01:00 завтра  ·  Невідомо",StatusRows199.row(48,50,Schedule.UNKNOWN));
 }
}
