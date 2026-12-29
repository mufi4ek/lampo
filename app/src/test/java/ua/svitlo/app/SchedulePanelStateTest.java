package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class SchedulePanelStateTest {
 @Test public void switchingDayClosesChanges(){SchedulePanelState s=new SchedulePanelState();s.toggleChanges();assertTrue(s.selectDay(true));assertTrue(s.isTomorrow());assertFalse(s.isChangesOpen());assertFalse(s.selectDay(true));}
 @Test public void newAddressResetsPanel(){SchedulePanelState s=new SchedulePanelState();s.resetFor("a");s.selectDay(true);s.toggleChanges();s.resetFor("a");assertTrue(s.isChangesOpen());s.resetFor("b");assertFalse(s.isTomorrow());assertFalse(s.isChangesOpen());}
 @Test public void repeatedTapsDoNotChangeSelectionOrExpandedDetails(){
  SchedulePanelState s=new SchedulePanelState();s.resetFor("address|day");
  assertTrue(s.selectDay(true));s.toggleChanges();assertFalse(s.selectDay(true));assertTrue(s.isChangesOpen());
  assertTrue(s.selectDay(false));assertFalse(s.isTomorrow());assertFalse(s.isChangesOpen());
  assertTrue(s.selectDay(true));assertTrue(s.selectDay(false));assertFalse(s.selectDay(false));
 }
}
