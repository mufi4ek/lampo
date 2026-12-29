package ua.svitlo.app;
import java.text.Normalizer;
import java.util.*;
final class AddressSearch {
 static String normalize(String s){return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFKC).replaceAll("[’ʼ‘`']", "").replaceAll("(?iu)\\b(вулиця|вул|проспект|просп|провулок|пров|місто|м)\\b\\.?", " ").replaceAll("[^\\p{L}\\p{N}]+"," ").trim().replaceAll(" +"," ");}
 static boolean matches(String title,String query){String t=normalize(title),q=normalize(query);if(q.isEmpty()||t.contains(q))return true;for(String word:q.split(" ")){boolean found=false;for(String x:t.split(" ")){if(x.startsWith(word)||word.length()>=4&&x.length()>=4&&distance(x,word)<=1){found=true;break;}}if(!found)return false;}return true;}
 static int distance(String a,String b){if(Math.abs(a.length()-b.length())>1)return 2;int[] prev=new int[b.length()+1],next=new int[b.length()+1];for(int j=0;j<prev.length;j++)prev[j]=j;for(int i=1;i<=a.length();i++){next[0]=i;for(int j=1;j<=b.length();j++)next[j]=Math.min(Math.min(next[j-1]+1,prev[j]+1),prev[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));int[] swap=prev;prev=next;next=swap;}return prev[b.length()];}
 private AddressSearch(){}
}
