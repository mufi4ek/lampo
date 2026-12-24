package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class SchedulePanelStateTest {
 @Test public void switchingDayClosesChanges(){SchedulePanelState s=new SchedulePanelState();s.toggleChanges();assertTrue(s.selectDay(true));assertTrue(s.isTomorrow());assertFalse(s.isChangesOpen());assertFalse(s.selectDay(true));}
 @Test public void newAddressResetsPanel(){SchedulePanelState s=new SchedulePanelState();s.resetFor("a");s.selectDay(true);s.toggleChanges();s.resetFor("a");assertTrue(s.isChangesOpen());s.resetFor("b");assertFalse(s.isTomorrow());assertFalse(s.isChangesOpen());}
}
