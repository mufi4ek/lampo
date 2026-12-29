package ua.svitlo.app;
import java.util.*;
public final class AddressCatalog173Test {public static void main(String[] args){
 List<AddressCatalog173.Observation> a=AddressCatalog173.find("kyiv-region","м. Біла Церква","вулиця Іванціва Володимира","11");
 assert a.size()==1&&a.get(0).groups.equals("2.2 / 5.2")&&a.get(0).date.equals("28.02.2026");assert AddressCatalog173.ambiguous(a);
 assert AddressCatalog173.find("kyiv-region","Біла Церква","вул. Іванціва Володимира","20/Б").get(0).groups.equals("4.1");
 assert AddressCatalog173.find("kyiv-region","Біла Церква","вул. Іванціва Володимира","20Б").isEmpty();
 assert AddressCatalog173.find("kyiv-region","Біла Церква","пров. Іванціва Володимира","11").isEmpty();
 assert AddressCatalog173.find("kyiv","Біла Церква","вул. Іванціва Володимира","11").isEmpty();
 assert AddressCatalog173.find("kyiv-region","Тетіїв","вул. Київська","2").size()==2;
 assert AddressCatalog173.ambiguous(AddressCatalog173.find("kyiv-region","Тетіїв","вул. Київська","2"));
 assert !AddressCatalog173.ambiguous(AddressCatalog173.find("kyiv-region","Тетіїв","вул. Київська","3"));
 System.out.println("AddressCatalog173 OK");
}}
