package ua.svitlo.app;
public final class AutoAddress148Test {
 public static void main(String[] args){
  AutoAddress148 a=new AutoAddress148();
  assert !a.observe("A",0,1);assert a.pending();
  assert !a.observe("B",30000,2);assert !a.observe("A",60000,3);
  assert !a.observe("A",90000,3); // same cached fix
  assert a.observe("A",90000,4);assert !a.pending();
  a.manual();assert !a.observe("A",120000,5);assert a.manualOverride();
  assert !a.observe("B",150000,6);assert !a.observe("A",180000,7);assert a.manualOverride();
  assert !a.observe("B",210000,8);assert a.observe("B",240000,9);assert !a.manualOverride();
  a.reset();a.manual();assert !a.observe("C",0,1);assert !a.observe("C",30000,2);assert a.manualOverride();
  a.clearPending();assert !a.observe("D",60000,3);assert !a.observe("D",400000,4);assert a.observe("D",430000,5);
  assert AutoAddress148.eligible(20,0);assert !AutoAddress148.eligible(Float.NaN,0);assert !AutoAddress148.eligible(36,0);assert !AutoAddress148.eligible(10,90000000001L);assert !AutoAddress148.eligible(10,-1);
 }
}
