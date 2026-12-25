package examples;

import java.util.List;

///The choices of a search.
interface Guide{
  ///The premises to try: a guess is done when none of them gives an answer.
  List<Premise> ready(List<Premise> all, Env env);
  ///The most steps to solve one premise.
  long steps();
  <T> List<T> some(List<T> all);
  ///More values of the metavariables.
  List<Env> guess(List<Premise> todo, Env env);
}
