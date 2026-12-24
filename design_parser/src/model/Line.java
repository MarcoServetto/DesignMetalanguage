package model;

import java.util.List;

import message.Slice;

public record Line(List<String> above, Slice code, String comment){}
