-- expect: same
-- Method calls on strings go through the string metatable: PZ's string extensions
-- (ISRichTextPanel / MainOptions use s:contains; the main menu stays empty without it)
-- and the Kahlua-semantics shims (UTF-16 len/sub) must answer s:f() as well as string.f(s).
local s = "für,a"
return s:contains(","), s:contains("x"), ("  pad  "):trim(), s:len(), ("abc"):sub(2, 2),
  ("x"):contains("x"), ("abc"):upper()
