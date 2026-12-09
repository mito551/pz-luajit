-- expect: same
local t = {}
table.insert(t, 'a')
table.insert(t, 'b')
table.insert(t, 1, 'z')
local r1 = table.remove(t)
local c = table.concat({1, 2, 3}, '-')
local r2 = table.remove(t, 1)
return t[1], r1, c, r2, table.remove({})
