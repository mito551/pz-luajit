-- bench: tostring over mixed values
local t = {1, "x", 2.5, true}
local n = 0
for i = 1, 100000 do
  n = n + #tostring(i) + #tostring(t) + #tostring(0.5) + #tostring(true)
end
return 100000
