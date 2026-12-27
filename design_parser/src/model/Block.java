package model;

import java.util.List;

public record Block(Kind kind, Line head, Slice name, Slice content, List<Line> lines, List<String> below){}
