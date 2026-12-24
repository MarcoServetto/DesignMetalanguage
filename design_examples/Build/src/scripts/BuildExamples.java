// java -ea scripts/BuildExamples.java
package scripts;

public final class BuildExamples{
  static void main() throws Exception{
    System.out.println("Built "+ModularBuild.jar("DesignParser", ModularBuild.parser));
    System.out.println("Built "+ModularBuild.jar("DesignForms", ModularBuild.forms));
    System.out.println("Built "+ModularBuild.jar("DesignExamples", ModularBuild.root));
  }
}
