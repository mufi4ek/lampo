package ua.svitlo.app;
import java.io.*;
import java.net.SocketTimeoutException;
import java.util.concurrent.atomic.AtomicLong;
public final class Transport136Test {
 public static void main(String[] args)throws Exception{
  String url=UpdatePolicy.SITE+"/download/apk",sha="a".repeat(64);
  assert UpdatePolicy.validManifest("1.5.8",url,sha,1024,136);
  assert !UpdatePolicy.validManifest("1.5.8",url,sha,0,136);
  assert !UpdatePolicy.validManifest("1.5.8",url,sha,UpdatePolicy.MAX+1,136);
  assert !UpdatePolicy.validManifest("1.5.8",url,sha,1024,Long.MAX_VALUE);
  assert !UpdatePolicy.validManifest("1.5.8",url+"#x",sha,1024,136);
  assert !UpdatePolicy.validManifest("1.5.8",UpdatePolicy.SITE+"/download/%61pk",sha,1024,136);
  assert !UpdatePolicy.trusted("http://lampo-svit.pp.ua/download/apk");
  assert !UpdatePolicy.trusted("https://lampo-svit.pp.ua.evil.example/download/apk");
  assert !UpdatePolicy.trusted("https://other@lampo-svit.pp.ua/download/apk");
  assert !UpdatePolicy.trusted("https://lampo-svit.pp.ua:444/download/apk");
  assert !UpdatePolicy.trusted("not a URI");
  byte[] data={1,2,3,4};
  assert java.util.Arrays.equals(data,ResponseLimits.read(new ByteArrayInputStream(data),4,1000,()->0L));
  try{ResponseLimits.read(new ByteArrayInputStream(data),3,1000,()->0L);throw new AssertionError();}catch(IOException expected){assert expected.getMessage().equals("Response too large");}
  AtomicLong clock=new AtomicLong();
  try{ResponseLimits.read(new ByteArrayInputStream(data),4,2,clock::incrementAndGet);throw new AssertionError();}catch(SocketTimeoutException expected){}
  Thread.currentThread().interrupt();
  try{ResponseLimits.read(new ByteArrayInputStream(data),4,1000,()->0L);throw new AssertionError();}catch(InterruptedIOException expected){}finally{Thread.interrupted();}
 }
}
