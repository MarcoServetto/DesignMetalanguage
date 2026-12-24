package scripts;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.spi.ToolProvider;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class ModularBuild{
  static final Path root= Path.of("").toAbsolutePath().getParent().getParent();
  static final Path out= root.resolve("out");
  static final Path testJars= root.resolve("testJars");
  static Path jar() throws IOException{
    var classes= javac("DesignParser", "src", "srcModule");
    var jar= out.resolve("DesignParser.jar");
    run("jar", List.of("--create", "--file", jar.toString(), "-C", classes.toString(), "."));
    return jar;
  }
  static Path tests() throws IOException{ return javac("tests", "src", "test", "testModule"); }
  static int runTests(Path classes) throws IOException, InterruptedException{
    var classPath= Stream.concat(Stream.of(classes), jars()).map(Path::toString).collect(Collectors.joining(File.pathSeparator));
    return new ProcessBuilder(java().toString(), "-ea", "-Ddesigns="+root.resolve("designs"), "-cp", classPath, "org.junit.platform.console.ConsoleLauncher",
      "execute", "--scan-class-path="+classes, "--include-classname=.*", "--details=summary", "--disable-ansi-colors").inheritIO().start().waitFor();
  }
  private static Path java(){ return Path.of(System.getProperty("java.home"), "bin", "java"); }
  private static Stream<Path> jars() throws IOException{ return walk(testJars).filter(p -> p.toString().endsWith(".jar")); }
  private static Path javac(String name, String... folders) throws IOException{
    var classes= out.resolve(name);
    for (var p : Files.exists(classes) ? walk(classes).sorted(Comparator.reverseOrder()).toList() : List.<Path>of()){ Files.delete(p); }
    var args= new ArrayList<>(List.of("-encoding", "UTF-8", "-Xlint:all,-missing-explicit-ctor", "-Werror", "-d", classes.toString(), "--module-path", testJars.toString()));
    for (var folder : folders){ walk(root.resolve(folder)).map(Path::toString).filter(p -> p.endsWith(".java")).forEach(args::add); }
    run("javac", args);
    return classes;
  }
  private static Stream<Path> walk(Path folder) throws IOException{
    try(var files= Files.walk(folder)){ return files.toList().stream(); }
  }
  private static void run(String tool, List<String> args){
    var code= ToolProvider.findFirst(tool).orElseThrow().run(System.out, System.err, args.toArray(String[]::new));
    if (code != 0){ throw new Error(tool+" failed"); }
  }
}
