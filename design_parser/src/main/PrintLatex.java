package main;

import printer.Latex;

public final class PrintLatex{
  static void main(String[] args){ Folder.run(args, Latex::of); }
}
