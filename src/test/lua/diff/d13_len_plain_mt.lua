-- expect: same
local t = setmetatable({1, 2, 3}, {__len = function() return 99 end})
local n = 0
for i = 1, 100 do n = n + #t end                     -- __len stays ignored on plain tables, in the JIT too
return #t, n
