-- expect: same
local a = {1, 2, 3, 4, 5}; a[3] = nil                -- hole in the middle
local b = {1, nil, 3}
local c = {1, 2, nil, 4, x = 1, y = 2}               -- hash keys count in Kahlua's search window
local d = {}; for i = 1, 10 do d[i] = i end; d[5] = nil; d[9] = nil
local n = 0
for i = 1, 200 do n = n + #c end                     -- the JIT's length path too
return #a, #b, #c, #d, n
