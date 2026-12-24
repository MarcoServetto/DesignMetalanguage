package main;

public final class CheckDesign{
  static void main(String[] args){
    Folder.run(args, d -> "No errors in "+d.files().size()+" design files.");
  }
}
