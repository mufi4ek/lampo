package ua.svitlo.app;
import java.nio.file.*;
public final class WebContract152Test {
 public static void main(String[] args)throws Exception{
  for(String line:Files.readAllLines(Path.of("fixtures/half-hours.tsv"))){String[] p=line.split("\\t");assert Schedule.half(p[0],0)==p[1].charAt(0)-'0':line;assert Schedule.half(p[0],1)==p[1].charAt(1)-'0':line;}
  System.out.println("Shared web schedule fixtures passed");
 }
}
