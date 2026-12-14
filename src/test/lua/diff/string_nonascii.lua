-- expect: same
local e = string.char(233)
local E = string.char(201)
local s = "caf" .. e
local S = "CAF" .. E
return string.len(s), string.sub(s, 1, 3), string.sub(s, 4, 4),
  string.upper(s), string.lower(S),
  string.reverse(s), string.byte(s, 4),
  string.find(s, e), string.gsub(s, e, "e")
