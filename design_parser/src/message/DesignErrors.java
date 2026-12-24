package message;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

@SuppressWarnings("serial")
public final class DesignErrors extends RuntimeException{
  public final List<DesignError> errors;
  private DesignErrors(List<DesignError> errors){
    super(Message.of(errors));
    this.errors = errors;
  }
  public static final class Collector{
    private final ArrayList<DesignError> errors= new ArrayList<>();
    public void attempt(Runnable r){
      try{ r.run(); }
      catch (DesignError e){ errors.add(e); }
    }
    public void attempt(String inspecting, Slice section, Runnable r){
      attempt(() -> {
        try{ r.run(); }
        catch (DesignError e){ throw e.inside(inspecting, section); }
      });
    }
    public void endRound(){
      if (!errors.isEmpty()){ throw new DesignErrors(List.copyOf(errors)); }
    }
  }
  public static <T> T round(Function<Collector,T> f){
    var c= new Collector();
    var res= f.apply(c);
    c.endRound();
    return res;
  }
}
