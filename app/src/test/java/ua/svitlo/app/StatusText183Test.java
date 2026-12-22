package ua.svitlo.app;
import java.time.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class StatusText183Test {
 private final ZonedDateTime now=LocalDateTime.of(2026,12,22,12,0).atZone(Schedule.ZONE);
 @Test public void onToday(){assertEquals("Світло є до 14:00",StatusText183.format(Schedule.ON,now.plusHours(2).toInstant().toEpochMilli(),now));}
 @Test public void offTomorrow(){assertEquals("Світла немає до 14:00 завтра",StatusText183.format(Schedule.OFF,now.plusHours(26).toInstant().toEpochMilli(),now));}
 @Test public void unknown(){assertEquals("Немає даних",StatusText183.format(Schedule.UNKNOWN,now.plusHours(2).toInstant().toEpochMilli(),now));}
 @Test public void maybe(){assertEquals("Можливе відключення",StatusText183.format(Schedule.MAYBE,now.plusHours(2).toInstant().toEpochMilli(),now));}
 @Test public void expired(){assertEquals("Світло є",StatusText183.format(Schedule.ON,now.toInstant().toEpochMilli(),now));}
}
