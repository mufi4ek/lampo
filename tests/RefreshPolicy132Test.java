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
 }
}
