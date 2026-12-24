package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class RenderNavigationStateTest {
 @Test public void restoresTabOffset(){RenderNavigationState s=new RenderNavigationState();s.tab=0;s.address=0;assertEquals(0,s.prepare(1,0,false,false,120).offset);s.tab=1;assertEquals(120,s.prepare(0,0,false,false,30).offset);}
 @Test public void restoresOverviewOffset(){RenderNavigationState s=new RenderNavigationState();s.tab=0;s.address=0;s.overview=true;assertEquals(0,s.prepare(0,0,false,false,90).offset);s.overview=false;assertEquals(90,s.prepare(0,0,true,false,12).offset);}
}
