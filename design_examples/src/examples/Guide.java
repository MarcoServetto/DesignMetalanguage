package examples;

import java.util.List;

interface Guide{
  List<Premise> ready(List<Premise> all, Env env);
  long steps();
  <T> List<T> some(List<T> all);
  List<Env> guess(List<Premise> todo, Env env);
}
