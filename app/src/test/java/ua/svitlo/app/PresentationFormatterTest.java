package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class PresentationFormatterTest {
 @Test public void notificationTimes() {
  assertEquals("00:00", NotificationFormatter.timeRule150(0));
  assertEquals("23:59", NotificationFormatter.timeRule150(1439));
  assertEquals("15, 30 хв", NotificationFormatter.leadText(new int[]{15,30}));
 }
 @Test public void communityWithoutData() {
  assertEquals("kyiv|1.1", ReportFormatter.reportKey("kyiv","1.1"));
  assertEquals("", ReportFormatter.trustLabel(null));
  assertEquals("Перевіряємо голоси…", ReportFormatter.compactReport(null));
 }
}
