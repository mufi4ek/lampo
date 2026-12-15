package ua.svitlo.app;

import java.net.URI;

/** Pure validation rules shared by updater manifest and transport. */
final class UpdatePolicy {
 static final String SITE="https://lampo-svit.pp.ua";
 static final long MAX=50L*1024*1024;
 static boolean trusted(String url){
  if(url==null||url.length()>2048)return false;
  try{
   URI u=URI.create(url);
   return "https".equals(u.getScheme())&&"lampo-svit.pp.ua".equals(u.getHost())&&u.getUserInfo()==null&&u.getFragment()==null&&(u.getPort()==-1||u.getPort()==443);
  }catch(IllegalArgumentException e){return false;}
 }
 static boolean validVersion(long code){return code>0&&code<=2100000000L;}
 static boolean validManifest(String version,String url,String hash,long size,long code){
  if(!validVersion(code)||version==null||!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")||version.length()>32||hash==null||!hash.matches("[a-fA-F0-9]{64}")||size<=0||size>MAX||!trusted(url))return false;
  return "/download/apk".equals(URI.create(url).getRawPath());
 }
 private UpdatePolicy(){}
}
