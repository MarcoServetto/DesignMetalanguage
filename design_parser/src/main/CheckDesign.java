package main;

public final class CheckDesign{
  static void main(String[] args){
    Folder.run(args, d -> "No errors in "+d.files().size()+(d.files().size() == 1 ? " design file." : " design files."));
  }
}
