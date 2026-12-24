package main;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;

import message.DesignErrors;
import message.Message;
import model.Source;
import model.Design;
import parser.Parser;

public final class Folder{
  private static final String extension= ".design";
  public static void run(String[] args, Function<Design,String> f){
    if (args.length != 1){ end(2, wrong(args.length+" arguments")); }
    var folder= Path.of(args[0]);
    if (!folder.isAbsolute()){ end(2, wrong(Message.disp(args[0])+" is not an absolute path")); }
    if (!Files.isDirectory(folder)){ end(2, wrong(Message.disp(args[0])+" is not a folder")); }
    var sources= sources(folder);
    if (sources.isEmpty()){ end(2, "No "+extension+" file in "+folder); }
    try{ end(0, f.apply(Parser.written(sources))); }
    catch (DesignErrors e){ end(1, e.getMessage()); }
  }
  private static String wrong(String found){ return "Expected one argument: the absolute path of a folder containing "+extension+" files.\nFound: "+found+"."; }
  private static Error end(int code, String msg){
    new PrintStream(System.out, true, StandardCharsets.UTF_8).println(msg);
    System.exit(code);
    return new Error();
  }
  public static List<Source> sources(Path folder){
    try(var files= Files.walk(folder)){
      return files.filter(p -> p.toString().endsWith(extension) && Files.isRegularFile(p)).sorted().map(p -> source(folder, p)).toList();
    }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  private static Source source(Path folder, Path file){
    try{ return Source.of(folder.relativize(file).toString().replace('\\', '/'), Files.readString(file)); }
    catch (CharacterCodingException e){ throw end(2, "The file "+file+" is not valid UTF-8."); }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
}
