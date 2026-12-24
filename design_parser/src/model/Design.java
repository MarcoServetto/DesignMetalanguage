package model;

import java.util.List;

import message.Source;

public record Design(Table table, List<File> files){
  public record File(Source source, List<Section> sections){}
}
