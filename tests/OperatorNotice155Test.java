package ua.svitlo.app;
public final class OperatorNotice155Test {
 public static void main(String[] args){
  assert OperatorNotice155.visible("Ми проводимо технічні роботи, деякі сервіси тимчасово недоступні. Повідомляйте про відсутність світла в чат-боті Viber або Telegram",false).isEmpty();
  assert OperatorNotice155.visible("Оператор змінив графік.",false).equals("Оператор змінив графік.");
  assert OperatorNotice155.visible("Аварійні графіки не діють. Звертайтеся у Viber.",true).equals("Аварійні графіки не діють.");
  String mixed=OperatorNotice155.visible("Тривають роботи. Аварійні графіки не діють, звертайтеся в Telegram.",true);
  assert mixed.contains("Важливе повідомлення")&&!mixed.contains("Telegram");
  assert OperatorNotice155.visible(null,false).isEmpty();
  assert OperatorNotice155.visible("Viber",true).contains("Важливе повідомлення");
  System.out.println("Operator notice tests passed");
 }
}
