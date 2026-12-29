package ua.svitlo.app;
public final class AddressHints172Test {public static void main(String[] args){
 assert AddressHints172.find("kyiv-region","м. Тетіїв","вулиця Київська","3").recent.equals("6.1");
 assert AddressHints172.find("kyiv-region","Тетіїв","вул. Київська","2").old.equals("6.2");
 assert AddressHints172.find("kyiv-region","Тетіїв","вул. Київська","27").recent.equals("6.1 / 6.2");
 assert AddressHints172.find("kyiv-region","Тетіїв","пров. Київський","3")==null;
 assert AddressHints172.find("kyiv","Тетіїв","вул. Київська","3")==null;
 assert AddressHints172.find("kyiv-region","Обухів","вул. Київська","3")==null;
 assert AddressHints172.find("kyiv-region","Тетіїв","вул. Київська","03")==null;
 assert AddressHints172.find("kyiv-region","Тетіїв","вул. Київська","3А")==null;
 System.out.println("AddressHints172 OK");
}}
