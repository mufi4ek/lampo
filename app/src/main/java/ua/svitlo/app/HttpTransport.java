package ua.svitlo.app;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/** Bounded HTTP downloads; API authentication is never attached to external mirrors. */
final class HttpTransport {
 private static final String LAMPO_API="https://api.lampo.pp.ua";
 private static final String SITE="https://www.dtek-krem.com.ua/ua/shutdowns";
 static String download(Context context,String endpoint,int max)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();try{if(endpoint.startsWith(LAMPO_API+"/")){ApiAuth.apply(context,c);}c.setConnectTimeout(7000);c.setReadTimeout(9000);c.setRequestProperty("Accept-Encoding","gzip");c.setRequestProperty("Accept",endpoint.equals(SITE)?"text/html":"application/json");c.setRequestProperty("User-Agent","Lampo-Android/0.5");c.setUseCaches(false);if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream raw=c.getInputStream();InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw ){return new String(ResponseLimits.read(in,max,15000,android.os.SystemClock::elapsedRealtime),StandardCharsets.UTF_8);}}finally{c.disconnect();}}
 static String resolveAddress(Context context,String json)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(LAMPO_API+"/address/resolve").openConnection();try{c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setDoOutput(true);c.setConnectTimeout(7000);c.setReadTimeout(32000);c.setRequestProperty("Content-Type","application/json; charset=UTF-8");c.setRequestProperty("Accept","application/json");ApiAuth.apply(context,c);if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
  byte[] bytes=json.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);
  try(OutputStream out=c.getOutputStream()){out.write(bytes);}int status=c.getResponseCode();if(status!=200)throw new Reliability.HttpError(status,c.getHeaderField("Retry-After"));try(InputStream in=c.getInputStream()){return new String(ResponseLimits.read(in,256*1024,32000,android.os.SystemClock::elapsedRealtime),StandardCharsets.UTF_8);}}finally{c.disconnect();}
 }
 private HttpTransport() {}
}
