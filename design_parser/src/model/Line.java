package model;

import java.util.List;


public record Line(List<String> above, Slice code, String comment){}
