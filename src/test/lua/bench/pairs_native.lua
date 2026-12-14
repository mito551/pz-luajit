-- bench: pairs over native table
local t = {a = 1, b = 2, c = 3, d = 4, e = 5, f = 6, g = 7, h = 8}
local sum = 0
for i = 1, 50000 do
  for _, v in pairs(t) do
    sum = sum + v
  end
end
return 50000
