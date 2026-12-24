package model;

import java.util.List;


public record Design(Table table, File preface, List<File> files){
  public record File(Source source, List<Section> sections){}
}
