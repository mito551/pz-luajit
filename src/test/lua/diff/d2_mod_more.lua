-- expect: same
local sum = 0
for j = 1, 200 do                                    -- hot: the JIT's integer and number paths too
  for i = -7, 7 do sum = sum + (i % 3) * j + (i % -4) + (i + 0.5) % 2 end
end
local a, b = -5.5, 2
return sum, a % b, 5.5 % -2, -7 % 2, 7 % -3, -7 % 3
