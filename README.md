# DesignMetalanguage

A paper on the design metalanguage of `designs/DesignSpecification` in https://github.com/MarcoServetto/ZeroToHero, for ECOOP 2027 (round 2).

The paper uses the LIPIcs class `lipics-v2021.cls` (v2021.1.3), committed together with its logos.
The option `anonymous` of the class gives the double-anonymous submission; removing `anonymous` gives the camera-ready version.

Build: `latexmk -pdf paper.tex`

## The paper on type inference

`literal_inference_paper` is a second paper, in the same format, on the type inference of the design `design_parser/designs/literal_inference`.
The grammars, the rules and the Stories of that paper are in `literal_inference_paper/design.tex`, printed from the design: to change a rule, change the design and print it again with `main.PrintLatex` of `design_parser`.

Build, from `literal_inference_paper`: `latexmk -pdf literal_inference.tex`
