package model;

import java.util.List;

///The name is the text between the keyword and the colon, the content is the text after the colon.
public record Block(Kind kind, Line head, Slice name, Slice content, List<Line> lines, List<String> below){}
