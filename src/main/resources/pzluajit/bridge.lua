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
	assert = assert, pzkorder = pzkorder,
	string = string, table = table, math = math, coroutine = coroutine,
	debug = debug, next = next,
}


local function finish(ok, ...)
	if ok then return ... end
	error((...), 0)
end

local wrappedFuncs = setmetatable({}, {__mode = "v"})
local javaFuncIds = setmetatable({}, {__mode = "k"})

local function wrap(id)
	local f = wrappedFuncs[id]
	if f == nil then
		f = function(...) return finish(dispatch(id, ...)) end
		wrappedFuncs[id] = f
		javaFuncIds[f] = id
	end
	return f
end

-- id -> userdata, weak values: the userdata itself is not kept alive by us.
local userdataByHandle = setmetatable({}, {__mode = "v"})

-- Lua object -> proxy id, weak keys so dead Lua objects drop their id.
local forwardProxyIds = setmetatable({}, {__mode = "k"})

local function protofn(f)
	local i = nat.debug.getinfo(f, "Su")
	return i.source, i.linedefined, i.nparams
end

local function tableget(t, k) return t[k] end
local function tableset(t, k, v) t[k] = v end

-- Task 9: error capture and stack snapshots. C frames between the error site
-- and the pcall boundary are kept (stock prints "at error"); Lua frames from
-- bridge.lua internals (dispatch wrappers) are skipped.

local function errcap(msg)
	local frames = {msg = msg}
	local k = 2
	local n = 0
	while true do
		local i = nat.debug.getinfo(k, "SnlfL")
		if i == nil then break end
		if i.what == "C" then
			if i.name == "pcall" or i.name == "xpcall" then break end
			n = n + 1
			frames[n] = {what = "C", name = i.name}
		elseif nat.string.find(i.short_src, "bridge.lua") == nil then
			n = n + 1
			frames[n] = {what = "Lua", src = i.source, short = i.short_src,
				name = i.name, line = i.currentline, func = i.func}
		end
		k = k + 1
	end
	return frames
end

-- Call-stack snapshot for Coroutine.getCallFrame/getCallframeTop.
-- i = 1 is the innermost real Lua frame. maxn <= 0 means "all".
local function snapshot(maxn, keepLocals)
	local out = {top = 0}
	local k = 2
	local n = 0
	while true do
		local i = nat.debug.getinfo(k, "SnlfL")
		if i == nil then break end
		if i.what == "C" then
			if n > 0 then break end
		elseif nat.string.find(i.short_src, "bridge.lua") == nil then
			n = n + 1
			local f = {what = "Lua", src = i.source, short = i.short_src,
				name = i.name, line = i.currentline, func = i.func,
				lines = {}, pc = 0, lnames = {}, lvalues = {}}
			if i.currentline > 0 then
				for ln in nat.pairs(i.activelines) do
					nat.table.insert(f.lines, ln)
				end
				nat.table.sort(f.lines)
				for idx, ln in nat.ipairs(f.lines) do
					if ln == i.currentline then f.pc = idx end
				end
			end
			if keepLocals then
				local li = 1
				while true do
					local name, value = nat.debug.getlocal(k, li)
					if name == nil then break end
					if nat.string.sub(name, 1, 1) ~= "(" then
						nat.table.insert(f.lnames, name)
						nat.table.insert(f.lvalues, value)
					end
					li = li + 1
				end
			end
			out[n] = f
			if maxn > 0 and n >= maxn then break end
		end
		k = k + 1
	end
	out.top = n
	return out
end

local function tostr(v) return nat.tostring(v) end

-- Foreign KahluaTable front tables (Task 11): a real Lua table per Java object,
-- reading/writing through the object's rawget/rawset via the fzidx/fzset C closures.
local foreignTables = setmetatable({}, { __mode = "v" })
local foreignDispatch = {}
local function newForeignFront(id)
	local t = {}
	local mt = {
		__index = function(tt, k)
			local ok, v = foreignDispatch.fzidx(tt, k)
			if ok then return v end
			nat.error(v, 0)
		end,
		__newindex = function(tt, k, v)
			local ok, err = foreignDispatch.fzset(tt, k, v)
			if not ok then nat.error(err, 0) end
		end,
		__len = foreignDispatch.fzlen,   -- D13: honoured by the patched VM because of __pzforeign
		__pzforeign = id,
	}
	nat.setmetatable(t, mt)
	foreignTables[id] = t
	return t
end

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

-- D11: Kahlua has no hex strings in tonumber without a base ("0x10" -> nil).
local function tonumbershim(v, base)
	if base == nil and nat.type(v) == "string" and nat.string.find(v, "^%s*[-+]?0[xX]") then
		return nil
	end
	return nat.tonumber(v, base)
end

local function buildString()
	local t = {}
	for k, v in nat.pairs(nat.string) do t[k] = v end
	t.dump = nil
	t.sub = strshim("sub")
	t.len = strshim("len")   -- D4: UTF-16 units, as # in the patched VM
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
	t.iter = slot.scratch.table.iter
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
	g.tonumber = tonumbershim
	g.ipairs = nat.ipairs
	g.pairs = nat.pairs
	g.collectgarbage = nat.collectgarbage
	g.getfenv = nat.getfenv
	g.setfenv = nat.setfenv
	g.assert = nat.assert
	g.tostring = tostringshim
	g.string = buildString()
	-- s:f() looks up the shared string metatable, not g.string: point it there, or PZ's
	-- s:contains/split/trim and the Kahlua-semantics shims are missing on method calls.
	nat.getmetatable("").__index = g.string
	g.table = buildTable()
	local fznext = slot.fznext
	local korder, rawget = nat.pzkorder, nat.rawget
	g.pzkorder = nil
	local pf = function(t)
		local mt = nat.getmetatable(t)
		if mt ~= nil and mt.__pzforeign ~= nil then
			local keys = fznext(t)
			local i = 0
			return function()
				i = i + 1
				local k = keys[i]
				if k == nil then return nil end
				return k, t[k]
			end, t, nil
		end
		-- D1: Kahlua tables are LinkedHashMaps. The patched VM numbers new keys; pzkorder returns
		-- nothing when the native order already matches (fewer than two live hash keys).
		local keys = korder and korder(t)
		if keys == nil then return nat.pairs(t) end
		local i = 0
		return function()
			while true do
				i = i + 1
				local k = keys[i]
				if k == nil then return nil end
				local v = rawget(t, k)
				if v ~= nil then return k, v end   -- removed during the loop: skipped, as in Kahlua
			end
		end, t, nil
	end
	local fi = function(t)
		local mt = nat.getmetatable(t)
		if mt ~= nil and mt.__pzforeign ~= nil then
			local i = 0
			return function()
				i = i + 1
				local v = t[i]
				if v == nil then return nil end
				return i, v
			end, t, 0
		end
		return nat.ipairs(t)
	end
	g.pairs = pf
	g.ipairs = fi
	g.table.pairs = pf
	g.table.ipairs = fi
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
	g.__classmetatables = slot.scratch.__classmetatables or {} -- keeps newrandom()/array ones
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
		local ok, err = mt.classset(o, k, v)
		if not ok then nat.error(err or "attempted index of non-table", 0) end
	end
	return mt
end

local defaultMt = classDefaultMt()
-- stock Kahlua resolves (5):intValue() through __classmetatables[Double.class]; same dispatcher
nat.debug.setmetatable(0, {__index = defaultMt.__index})

return {
	wrap = wrap,
	wrappedFuncs = wrappedFuncs,
	javaFuncIds = javaFuncIds,
	userdataByHandle = userdataByHandle,
	defaultMt = defaultMt,
	gcfn = gcfn,
	forwardProxyIds = forwardProxyIds,
	protofn = protofn,
	tableget = tableget,
	tableset = tableset,
	errcap = errcap,
	snapshot = snapshot,
	tostr = tostr,
	foreignTables = foreignTables,
	foreignDispatch = foreignDispatch,
	newForeignFront = newForeignFront,
	nat = nat,
	slot = slot,
	rebuild = rebuild,
}
