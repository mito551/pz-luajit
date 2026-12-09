-- expect: same
local s = 'aXb'
return s:len(), s:sub(1,1), ('abcdef'):sub(2,-2), s:upper(), s:lower(),
  ('abc'):rep(2), ('abc'):reverse(),
  ('aXbXc'):find('X'), ('aXbXc'):find('X', 2), ('aXb'):match('X'),
  ('a-b-c'):gsub('-', '+'),
  string.byte('AB', 1, 2), string.char(65, 66)
