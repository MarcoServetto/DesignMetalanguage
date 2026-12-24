package message;

import java.util.Optional;

import model.Slice;

@SuppressWarnings("serial")
public final class DesignError extends RuntimeException{
  final Code code;
  final Slice at;
  final Slice wide;
  Optional<Slice> section= Optional.empty();
  String inspecting= "the file";
  public DesignError(Code code, Slice at, Slice wide, String msg){
    super(msg.strip());
    assert at.line() == wide.line();
    this.code = code;
    this.at = at;
    this.wide = wide;
  }
  public DesignError(Code code, Slice at, String msg){ this(code, at, at, msg); }
  boolean isSame(DesignError e){ return code == e.code && at.equals(e.at) && getMessage().equals(e.getMessage()); }
  public DesignError inside(String inspecting, Slice section){
    this.inspecting = inspecting;
    this.section = Optional.of(section);
    return this;
  }
}
