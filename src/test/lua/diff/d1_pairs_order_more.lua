-- expect: same
local t = {}
for i = 1, 40 do t['k' .. (41 - i)] = i end          -- grows through several rehashes
t.k7 = nil                                           -- a removed key is skipped
t.k3 = 'again'                                       -- an existing key keeps its place
local s = ''
for k, v in pairs(t) do s = s .. k .. '=' .. tostring(v) .. ' ' end
local u = {b = 1, a = 2, c = 3}                      -- constructor (template) order
local s2 = ''
for k in pairs(u) do s2 = s2 .. k end
local n = 0
for k, v in pairs({10, 20, 30}) do n = n * 10 + k end  -- array part ascending
return s, s2, n
