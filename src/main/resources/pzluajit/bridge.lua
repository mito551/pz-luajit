-- Lua side of the Java bridge. Runs with two chunk arguments: the dispatch
-- upcall (int id, ... -> true, results... | false, message) and the userdata
-- __gc stub (userdata -> 0). Returns tables the Java side refs in the registry.

local dispatch, gcfn = ...

local nat = {
	pcall = pcall, error = error, setmetatable = setmetatable,
	getmetatable = getmetatable, rawget = rawget, rawset = rawset,
	rawequal = rawequal, select = select, unpack = unpack, type = type,
	tonumber = tonumber, tostring = tostring, ipairs = ipairs, pairs = pairs,
	collectgarbage = collectgarbage, getfenv = getfenv, setfenv = setfenv,
	assert = assert,
	string = string, table = table, math = math, coroutine = coroutine,
	debug = debug, next = next,
}


local function finish(ok, ...)
	if ok then return ... end
	error((...), 0)
end

local wf = setmetatable({}, {__mode = "v"})
local jfids = setmetatable({}, {__mode = "k"})

local function wrap(id)
	local f = wf[id]
	if f == nil then
		f = function(...) return finish(dispatch(id, ...)) end
		wf[id] = f
		jfids[f] = id
	end
	return f
end

-- id -> userdata, weak values: the userdata itself is not kept alive by us.
local udw = setmetatable({}, {__mode = "v"})

-- Lua object -> proxy id, weak keys so dead Lua objects drop their id.
local fwd = setmetatable({}, {__mode = "k"})

local function protofn(f)
	local i = nat.debug.getinfo(f, "Su")
	return i.source, i.linedefined, i.nparams
end

local function tableget(t, k) return t[k] end
local function tableset(t, k, v) t[k] = v end

-- Library parity layer (Task 6). nat captures the LuaJIT natives at bridge
-- load time; slot is filled by Java with the stock Kahlua scratch table and
-- its string/table/tostring entries; rebuild() assembles the game globals.

local slot = {}

local function nonascii(s)
	return nat.string.find(s, "[\128-\255]") ~= nil
end

-- Stock fallback for non-ASCII string arguments (Kahlua StringLib is UTF-16).
local function strshim(name)
	return function(s, ...)
		if nat.type(s) == "string" and nonascii(s) then
			return slot.string[name](s, ...)
		end
		return nat.string[name](s, ...)
	end
end

local function charshim(...)
	local n = nat.select("#", ...)
	for i = 1, n do
		local v = nat.select(i, ...)
		if nat.type(v) ~= "number" or v ~= nat.math.floor(v) or v > 127 or v < 0 then
			return slot.string.char(...)
		end
	end
	return nat.string.char(...)
end

local function formatshim(fmt, ...)
	for i = 1, nat.select("#", ...) do
		local a = nat.select(i, ...)
		local t = nat.type(a)
		if t ~= "string" and t ~= "number" and t ~= "boolean" and t ~= "nil" then
			return slot.string.format(fmt, ...)
		end
	end
	return nat.string.format(fmt, ...)
end

-- Kahlua number formatting is Java's; integers within int range print the
-- same natively, everything else routes to the stock tostring.
local function tostringshim(v)
	local t = nat.type(v)
	if t == "number" then
		if v == nat.math.floor(v) and nat.math.abs(v) <= 2147483647 then
			return nat.tostring(v)
		end
		return slot.tostring(v)
	end
	if t == "table" then
		local mt = nat.getmetatable(v)
		local f = mt and mt.__tostring or nil
		if f then return f(v) end
	end
	if t == "nil" or t == "boolean" or t == "string" then
		return nat.tostring(v)
	end
	return slot.tostring(v)
end

local function buildString()
	local t = {}
	for k, v in nat.pairs(nat.string) do t[k] = v end
	t.dump = nil
	t.sub = strshim("sub")
	t.byte = strshim("byte")
	t.reverse = strshim("reverse")
	t.upper = strshim("upper")
	t.lower = strshim("lower")
	t.find = strshim("find")
	t.match = strshim("match")
	t.gsub = strshim("gsub")
	t.char = charshim
	t.format = formatshim
	t.contains = slot.scratch.string.contains
	t.sort = slot.scratch.string.sort
	t.split = slot.scratch.string.split
	t.trim = slot.scratch.string.trim
	t.__index = t
	return t
end

local function buildTable()
	local t = {}
	for k, v in nat.pairs(nat.table) do t[k] = v end
	t.wipe = slot.scratch.table.wipe
	t.isempty = slot.scratch.table.isempty
	t.newarray = slot.scratch.table.newarray
	t.ipairs = nat.ipairs
	t.pairs = nat.pairs
	t.foreach = nil
	t.foreachi = nil
	t.getn = nil
	t.maxn = nil
	t.move = nil
	t.remove = function(a, b)
		if b == nil and nat.next(a) == nil then return nil end
		return nat.table.remove(a, b)
	end
	return t
end

local function buildMath()
	local t = {}
	for k, v in nat.pairs(nat.math) do t[k] = v end
	t.random = nil
	t.randomseed = nil
	return t
end

local function buildCoroutine()
	local t = {}
	for k, v in nat.pairs(nat.coroutine) do t[k] = v end
	t.isyieldable = nil
	t.__index = t
	return t
end

local function rebuild()
	local g = nat.getfenv()
	g.pcall = nat.pcall
	g.error = nat.error
	g.setmetatable = nat.setmetatable
	g.getmetatable = nat.getmetatable
	g.rawget = nat.rawget
	g.rawset = nat.rawset
	g.rawequal = nat.rawequal
	g.select = nat.select
	g.unpack = nat.unpack
	g.type = nat.type
	g.tonumber = nat.tonumber
	g.ipairs = nat.ipairs
	g.pairs = nat.pairs
	g.collectgarbage = nat.collectgarbage
	g.getfenv = nat.getfenv
	g.setfenv = nat.setfenv
	g.assert = nat.assert
	g.tostring = tostringshim
	g.string = buildString()
	g.table = buildTable()
	g.math = buildMath()
	g.coroutine = buildCoroutine()
	g.os = slot.scratch.os
	g.print = slot.scratch.print
	g.newrandom = slot.scratch.newrandom
	g.array = slot.scratch.array
	g.loadstream = slot.scratch.loadstream
	g.debugstacktrace = slot.scratch.debugstacktrace
	g.loadstring = slot.scratch.loadstring
	g.bytecodeloader = function() nat.error("bytecode not supported", 0) end
	g.__classmetatables = {}
	g._G = g
	return g
end

local function classDefaultMt()
	local mt = {__gc = gcfn}
	mt.__index = function(o, k)
		local ok, v = mt.classidx(o, k)
		if ok then return v end
		nat.error(v, 0)
	end
	mt.__newindex = function(o, k, v)
		local ok = mt.classset(o, k, v)
		if not ok then nat.error("attempted index of non-table", 0) end
	end
	return mt
end

return {
	wrap = wrap,
	wf = wf,
	jfids = jfids,
	udw = udw,
	defaultMt = classDefaultMt(),
	fwd = fwd,
	protofn = protofn,
	tableget = tableget,
	tableset = tableset,
	nat = nat,
	slot = slot,
	rebuild = rebuild,
}
