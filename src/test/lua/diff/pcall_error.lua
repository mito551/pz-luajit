-- expect: same
local ok1, e1 = pcall(function() error('boom', 0) end)
local ok2, e2 = pcall(function() error({code = 42}) end)
local ok3, e3 = pcall(function()
  local oki, ei = pcall(function() error('inner', 0) end)
  if not oki then error('outer', 0) end
end)
return ok1, e1, ok2, e2, ok3, e3
