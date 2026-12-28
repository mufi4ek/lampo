package ua.svitlo.app;
import java.net.URL;
import org.junit.Test;
import static org.junit.Assert.*;
public class ApiAuthOriginTest {
 @Test public void acceptsOnlyTrustedHttpsOrigin() throws Exception {
  assertTrue(ApiAuth.trusted(new URL("https://api.lampo.pp.ua/push/register")));
  assertTrue(ApiAuth.trusted(new URL("https://api.lampo.pp.ua:443/")));
  for(String url:new String[]{"http://api.lampo.pp.ua/","https://api.lampo.pp.ua.evil.example/","https://api.lampo.pp.ua@evil.example/","https://user@api.lampo.pp.ua/","https://api.lampo.pp.ua:8443/"})assertFalse(url,ApiAuth.trusted(new URL(url)));
  assertFalse(ApiAuth.trusted(null));
 }
}
