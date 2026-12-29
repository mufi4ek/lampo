package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class AddressHttpClientTest {
 @Test public void parsesCsrfMeta() {
  assertEquals("abc123", AddressHttpClient.pageToken("<meta name='csrf-token' content='abc123'>"));
  assertEquals("xyz", AddressHttpClient.pageToken("<META content='xyz' NAME='csrf-token'>"));
 }
 @Test public void ignoresUnrelatedMeta() {
  assertEquals("", AddressHttpClient.pageToken("<meta name='viewport' content='width=device-width'>"));
  assertEquals("", AddressHttpClient.pageToken(""));
 }
}
