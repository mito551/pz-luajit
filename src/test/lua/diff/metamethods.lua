-- expect: same
local mi = setmetatable({}, {__index = function(t, k) return k .. '?' end})
local mn = setmetatable({}, {__newindex = function(t, k, v) rawset(t, k, v .. '!') end})
mn.x = 'a'
local mc = setmetatable({}, {__call = function(self, x) return x * 2 end})
local mx = setmetatable({}, {__concat = function(a, b) return 'C' end})
local mu = setmetatable({}, {__unm = function() return -5 end})
local ms = setmetatable({}, {__tostring = function() return 'AS' end})
local ma = setmetatable({}, {__add = function() return 99 end})
return mi.foo, rawget(mn, 'x'), mc(21), 'x' .. mx, mx .. 'x', -mu, tostring(ms), ma + 1, 1 + ma, 's' + ma
