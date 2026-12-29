package ua.svitlo.app;
public final class RefreshPolicy132Test {
 public static void main(String[] args){
  assert RefreshPolicy132.prefer(20,100,10,200);
  assert !RefreshPolicy132.prefer(10,300,20,100);
  assert !RefreshPolicy132.prefer(20,99,20,100);
  assert RefreshPolicy132.prefer(20,101,20,100);
  assert RefreshPolicy132.prefer(20,100,20,100);
  assert !RefreshPolicy132.prefer(0,500,0,0);
  assert !RefreshPolicy132.prefer(20,0,20,100);
  assert RefreshPolicy132.reuse(1000,10999,10000);
  assert !RefreshPolicy132.reuse(1000,11000,10000);
  assert !RefreshPolicy132.reuse(1000,999,10000);
  assert !RefreshPolicy132.reuse(-1,1000,10000);
  assert RefreshPolicy132.conditional(true,"tag",null);
  assert RefreshPolicy132.conditional(true,"tag","tag");
  assert !RefreshPolicy132.conditional(false,"tag","tag");
  assert !RefreshPolicy132.conditional(true,"tag","other");
  assert !RefreshPolicy132.conditional(true,"","tag");
  long now=1_000_000L,old=800_000L;
  assert RefreshPolicy132.checkedAt(null,304,old,now,true)==old;
  assert RefreshPolicy132.checkedAt(null,304,0,now,true)==0;
  assert RefreshPolicy132.checkedAt(null,200,old,now,true)==now;
  assert RefreshPolicy132.checkedAt(null,200,old,now,false)==0;
  assert RefreshPolicy132.checkedAt("999",304,old,now,true)==999_000L;
  assert RefreshPolicy132.checkedAt("garbage",304,old,now,true)==0;
  assert RefreshPolicy132.checkedAt("-1",200,old,now,true)==0;
  assert RefreshPolicy132.checkedAt("1301",200,old,now,true)==0;
  assert RefreshPolicy132.checkedAt("9223372036854775807",200,old,now,true)==0;
  assert RefreshPolicy132.due(1000,500,5000);
  assert !RefreshPolicy132.due(1000,5999,5000);
  assert RefreshPolicy132.due(1000,6000,5000);
 }
}
