-- expect: same
local s = "caf" .. string.char(233)
return string.format("%d %s %.2f %x", 42, "ok", 1.5, 255),
  string.format("%04d|%s", 7, s),
  string.format("%% %q", "a\"b")
