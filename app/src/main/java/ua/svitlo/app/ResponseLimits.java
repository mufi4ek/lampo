package ua.svitlo.app;

import java.io.*;
import java.net.SocketTimeoutException;
import java.util.function.LongSupplier;

/** Limits decompressed response size and elapsed transfer time, independent of Android. */
final class ResponseLimits {
 static void check(long start,long now,long timeoutMillis)throws IOException{
  if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Interrupted");
  if(now-start>=timeoutMillis)throw new SocketTimeoutException("Response deadline");
 }
 static byte[] read(InputStream in,int max,long timeoutMillis,LongSupplier clock)throws IOException{
  if(max<=0||timeoutMillis<=0)throw new IllegalArgumentException();
  long start=clock.getAsLong();
  ByteArrayOutputStream out=new ByteArrayOutputStream(Math.min(max,8192));
  byte[] bytes=new byte[8192];
  while(true){
   check(start,clock.getAsLong(),timeoutMillis);
   int n=in.read(bytes);
   check(start,clock.getAsLong(),timeoutMillis);
   if(n<0)return out.toByteArray();
   if(n>max-out.size())throw new IOException("Response too large");
   if(n>0)out.write(bytes,0,n);
  }
 }
 private ResponseLimits(){}
}
