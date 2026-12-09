-- expect: same
local f = function() b = 5 end
local env = {b = 0}
setfenv(f, env)
f()
local g = function() return getfenv(1) end
local _, ge = pcall(g)
return env.b, ge ~= nil
