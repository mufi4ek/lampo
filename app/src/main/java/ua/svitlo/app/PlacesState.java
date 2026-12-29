package ua.svitlo.app;
import java.util.*;
import java.util.function.IntPredicate;
final class PlacesState {
 private PlacesState(){}
 static List<Integer> placeOrder(int size, IntPredicate exists, IntPredicate pinned){
  List<Integer> order=new ArrayList<>();
  for(int i=0;i<size;i++)if(exists.test(i)&&pinned.test(i))order.add(i);
  for(int i=0;i<size;i++)if(exists.test(i)&&!pinned.test(i))order.add(i);
  return order;
 }
}
