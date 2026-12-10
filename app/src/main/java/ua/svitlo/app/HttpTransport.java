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
 static String download(Context context,String endpoint,int max)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();if(endpoint.startsWith(LAMPO_API+"/")){ApiAuth.apply(context,c);}c.setConnectTimeout(7000);c.setReadTimeout(9000);c.setRequestProperty("Accept-Encoding","gzip");c.setRequestProperty("Accept",endpoint.equals(SITE)?"text/html":"application/json");c.setRequestProperty("User-Agent","Lampo-Android/0.5");try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream raw=c.getInputStream();InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;long deadline=android.os.SystemClock.elapsedRealtime()+15000;while((n=in.read(b))!=-1){if(android.os.SystemClock.elapsedRealtime()>deadline)throw new SocketTimeoutException("Response deadline");if(out.size()+n>max)throw new IOException("Response too large");out.write(b,0,n);}return out.toString(StandardCharsets.UTF_8.name());}}finally{c.disconnect();}}
 static String resolveAddress(Context context,String json)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(LAMPO_API+"/address/resolve").openConnection();c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setDoOutput(true);c.setConnectTimeout(7000);c.setReadTimeout(32000);c.setRequestProperty("Content-Type","application/json; charset=UTF-8");c.setRequestProperty("Accept","application/json");ApiAuth.apply(context,c);
  byte[] bytes=json.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);
  try{try(OutputStream out=c.getOutputStream()){out.write(bytes);}if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1){if(out.size()+n>256*1024)throw new IOException("Response too large");out.write(buffer,0,n);}return out.toString(StandardCharsets.UTF_8.name());}}finally{c.disconnect();}
 }
 private HttpTransport() {}
}
