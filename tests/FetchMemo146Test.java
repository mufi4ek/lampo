package ua.svitlo.app;
public final class FetchMemo146Test {
 public static void main(String[] args){
  FetchMemo146 m=new FetchMemo146(2,500);
  m.success("a","{}","a",4,100);
  assert m.get("a",100).checked==4;
  assert m.get("a",10099)!=null;
  assert m.get("a",10100)==null;
  m.failure("a",429,20000);assert m.get("a",24999).status==429;assert m.get("a",25000)==null;
  m.failure("b",401,30000);assert m.get("b",30000)==null;
  m.failure("b",503,30000);assert m.get("b",30000).status==503;
  m.success("b","{}","b",8,30001);assert m.get("b",30001).status==0;
  m.success("a","{}","a",7,30002);m.get("b",30002);m.success("c","{}","c",9,30003);
  assert m.size()==2&&m.get("a",30003)==null&&m.get("b",30003)!=null;
  m.success("huge","x".repeat(1000),"",10,30004);assert m.get("huge",30004)==null&&m.weight()<=500;
  assert m.get("b",0)==null&&m.size()==0;
  FetchMemo146 small=new FetchMemo146(10,270);
  small.success("a","{}","",1,1);small.success("b","{}","",2,2);small.success("c","{}","",3,3);
  assert small.size()==2&&small.weight()<=270&&small.get("a",3)==null;
 }
}
