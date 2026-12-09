-- expect: diverge D1
local t = {}
t.a = 1
t.b = 2
t.c = 3
t.z = 4
t.q = 5
local s = ''
for k in pairs(t) do s = s .. k end
return s
