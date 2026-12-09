-- expect: same
local mt = {__eq = function() return true end}
local A = setmetatable({}, mt)
local B = setmetatable({}, mt)
return A == B, A ~= B
