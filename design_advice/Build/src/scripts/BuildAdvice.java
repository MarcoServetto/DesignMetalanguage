// java -ea scripts/BuildAdvice.java
package scripts;

public final class BuildAdvice{
  static void main() throws Exception{
    System.out.println("Built "+ModularBuild.jar("DesignParser", ModularBuild.parser));
    System.out.println("Built "+ModularBuild.jar("DesignForms", ModularBuild.forms));
    System.out.println("Built "+ModularBuild.jar("DesignAdvice", ModularBuild.root));
  }
}
