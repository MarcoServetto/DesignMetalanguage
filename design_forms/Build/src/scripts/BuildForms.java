// java -ea scripts/BuildForms.java
package scripts;

public final class BuildForms{
  static void main() throws Exception{
    System.out.println("Built "+ModularBuild.jar("DesignParser", ModularBuild.parser));
    System.out.println("Built "+ModularBuild.jar("DesignForms", ModularBuild.root));
  }
}
