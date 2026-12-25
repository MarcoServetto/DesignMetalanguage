package main;

import java.util.stream.Collectors;

import model.Design;
import parser.Lexer;
import printer.Printer;

public final class PrintDesign{
  static void main(String[] args){ Folder.run(args, PrintDesign::print); }
  private static String print(Design d){
    var printer= new Printer(new Lexer(d.table()));
    return d.files().stream().map(f -> "//file "+f.source().name()+"\n\n"+printer.of(f).strip()).collect(Collectors.joining("\n\n"));
  }
}
