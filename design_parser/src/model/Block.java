package model;

import java.util.List;
import java.util.Optional;

import message.Slice;

public record Block(Kind kind, Line head, Optional<Slice> name, Slice content, List<Line> lines, List<String> below){}
