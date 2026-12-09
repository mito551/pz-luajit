-- expect: same
return tostring(0.3), tostring(1e15), tostring(9.007199254740992e15),
  tostring(1), tostring(-1), tostring(0.5), tostring(100),
  tostring(1e100), tostring(2^63)
