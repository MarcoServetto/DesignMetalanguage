// java -ea scripts/TestAll.java
package scripts;

public final class TestAll{
  static void main() throws Exception{ System.exit(ModularBuild.runTests(ModularBuild.tests())); }
}
