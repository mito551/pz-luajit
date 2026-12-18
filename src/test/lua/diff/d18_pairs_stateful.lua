-- expect: same
local t = { 10, 20 }
t.alpha = "a"
t.beta = "b"
t.gamma = "c"

-- 1. Direct 0-arg stateful iteration (LastOnesStanding LOS_Records / LOS_Core pattern)
local function getT() return t end
local walk = pairs(getT())
local out1 = {}
while true do
    local k, v = walk()
    if k == nil then break end
    out1[#out1 + 1] = tostring(k) .. "=" .. tostring(v)
end
-- Extra call after exhaustion returns nil
local afterK, afterV = walk()

-- 2. Empty table
local emptyIt = pairs({})
local emptyK = emptyIt()

-- 3. Delete and insert while iterator is paused (snapshot keys, live values)
local m = {}
m.one = 1
m.two = 2
m.three = 3
local mit = pairs(m)
local k1, v1 = mit()
m.two = nil
m.four = 4
local k2, v2 = mit()
local k3, v3 = mit()
local k4 = mit()

-- 4. Wrapper tail-calling pairs(t) (LOS_Live.livePairs pattern)
local function livePairs(tbl, filterOn)
    if not filterOn then return pairs(tbl) end
    local it = pairs(tbl)
    return function()
        local k, v
        repeat k, v = it() until k == nil or type(v) ~= "table" or not v.stored
        return k, v
    end
end
local items = {}
items.a = { id = "a", stored = false }
items.b = { id = "b", stored = true }
items.c = { id = "c", stored = false }

local live1 = {}
for k, v in livePairs(items, false) do live1[#live1 + 1] = k .. ":" .. v.id end
local live2 = {}
for k, v in livePairs(items, true) do live2[#live2 + 1] = k .. ":" .. v.id end
local liveIt = livePairs(items, false)
local lk1, lv1 = liveIt()

-- 5. pcall(pairs, t) and parenthesized (pairs(t))
local ok, pit = pcall(pairs, { x = 7 })
local pk, pv = pit()
local paren = {}
for k, v in (pairs({ p = 9 })) do paren[#paren + 1] = k .. "=" .. v end

return table.concat(out1, ","),
    afterK, afterV, emptyK,
    tostring(k1) .. "=" .. tostring(v1),
    tostring(k2) .. "=" .. tostring(v2),
    tostring(k3) .. "=" .. tostring(v3),
    k4,
    table.concat(live1, ","),
    table.concat(live2, ","),
    tostring(lk1) .. ":" .. tostring(lv1 and lv1.id),
    ok, pk, pv,
    table.concat(paren, ",")
