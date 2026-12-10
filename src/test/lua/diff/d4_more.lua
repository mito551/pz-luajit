-- expect: same
local s = "für"
local n = 0
for i = 1, 200 do n = n + #s end                     -- the JIT's length path too
return #"日本", #"😀", #"abc", string.len("é"), n,
  (0.1 + 0.2) .. "", 1e-4 .. "", 1234567.5 .. "", 1e7 .. "", 100.25 .. "", 2^53 .. "",
  123456789012345 .. "", -2.5e-7 .. "", 0.001 .. "", (-0.0) .. "", 3 .. ""
