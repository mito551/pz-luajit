-- expect: same
local co = coroutine.create(function(a)
  local b = coroutine.yield(a + 1)
  return b * 2
end)
local s1, v1 = coroutine.resume(co, 10)
local s2, v2 = coroutine.resume(co, 21)
local st = coroutine.status(co)
local w = coroutine.wrap(function()
  coroutine.yield('w1')
  return 'w2'
end)
local wv1 = w()
local wv2 = w()
local okE = pcall(co, 'x')
return s1, v1, s2, v2, st, wv1, wv2, okE
