package ua.svitlo.app;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.json.JSONObject;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=android.app.Application.class)
public class ReportPresentation201Test {
 @Test public void missingVotesAreNotZero() throws Exception {
  assertEquals("—",ReportFormatter.voteCount201(null,"on"));
  assertEquals("—",ReportFormatter.voteCount201(new JSONObject().put("on",-1),"on"));
  assertEquals("0 голосів",ReportFormatter.voteCount201(new JSONObject().put("on",0),"on"));
  assertEquals("1 голос",ReportFormatter.voteCount201(new JSONObject().put("on",1),"on"));
  assertEquals("2 голоси",ReportFormatter.voteCount201(new JSONObject().put("on",2),"on"));
  assertEquals("12 голосів",ReportFormatter.voteCount201(new JSONObject().put("on",12),"on"));
 }
 @Test public void ownVoteOnlyAfterConfirmedServerResponse() throws Exception {
  assertEquals("",ReportFormatter.ownState201(null));
  assertEquals("",ReportFormatter.ownState201(new JSONObject().put("myState","on").put("failed",true)));
  assertEquals("",ReportFormatter.ownState201(new JSONObject().put("myState","clear")));
  assertEquals("off",ReportFormatter.ownState201(new JSONObject().put("myState","off")));
  assertEquals("Твій голос: є світло",ReportFormatter.ownLabel201("on"));
 }
 @Test public void statusNeverSuggestsConsensusWithInsufficientVotes() throws Exception {
  JSONObject j=new JSONObject().put("enough",false);
  assertEquals("Потрібно щонайменше 3 активні голоси",ReportFormatter.summary201(j,false,false));
  assertEquals("Оновлюємо голоси…",ReportFormatter.summary201(j,true,false));
  assertTrue(ReportFormatter.summary201(j,false,true).contains("Не оновлено"));
 }
}
