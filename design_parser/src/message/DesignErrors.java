package message;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import model.Block;

@SuppressWarnings("serial")
public final class DesignErrors extends RuntimeException{
  private DesignErrors(String text){ super(text); }
  public static final class Collector{
    private static final int enough= 100;
    private final ArrayList<DesignError> errors= new ArrayList<>();
    public void attempt(Runnable r){
      try{ r.run(); }
      catch (DesignError e){ if (errors.stream().noneMatch(e::isSame)){ errors.add(e); } }
      if (errors.size() == enough){ endRound(); }
    }
    public void attempt(Block b, Runnable r){
      attempt(() -> {
        try{ r.run(); }
        catch (DesignError e){ throw e.inside("the "+b.kind().keyword+" section", b.head().code()); }
      });
    }
    public <A,B> List<B> each(Block b, List<A> as, Function<A,B> f){
      var res= new ArrayList<B>();
      as.forEach(a -> attempt(b, () -> res.add(f.apply(a))));
      return List.copyOf(res);
    }
    ///Forgets the errors. False if there was none.
    public boolean clear(){
      var res= !errors.isEmpty();
      errors.clear();
      return res;
    }
    public String text(){ return errors.isEmpty() ? "" : Message.of(errors); }
    public void endRound(){ endRound(""); }
    ///The report is shown before the errors.
    public void endRound(String report){
      if (!errors.isEmpty()){ throw new DesignErrors((report+"\n\n"+text()).strip()); }
    }
  }
}
