-- Lua side of the Java bridge. Runs with three chunk arguments: the userdata
-- __gc stub (userdata -> 0), the native pzjfid helper (func -> handleId | nil),
-- and the native leaf-trampoline pointer table for FFI-traceable leaf Java calls.

local gcfn, pzjfid, leafPtrs = ...

local nat = {
	pcall = pcall, error = error, setmetatable = setmetatable,
	getmetatable = getmetatable, rawget = rawget, rawset = rawset,
	rawequal = rawequal, select = select, unpack = unpack, type = type,
	tonumber = tonumber, tostring = tostring, ipairs = ipairs, pairs = pairs,
	collectgarbage = collectgarbage, getfenv = getfenv, setfenv = setfenv,
	assert = assert, pznonascii = pznonascii,
	string = string, table = table, math = math, coroutine = coroutine,
	debug = debug, next = next,
}
local nat_type = nat.type
local nat_select = nat.select
local tabclear = require("table.clear")
-- Private FFI handle captured BEFORE sandbox rebuild strips ffi from _G (Priority 5).
local ffi = require("ffi")
-- The defaults (1000 traces, 2 MB) overflow with many mods, and each overflow throws away all compiled code.
-- 20000 still filled up after 3 minutes in game; LuaJIT allows 65535.
-- Machine code must lie within 1 GB of libluajit, where a modded game leaves few gaps. LuaJIT gives up after 16
-- random tries and flushes, so it asks for 256 KB at a time, not 64; from 512 KB on, compiling gets slower.
require("jit").opt.start("maxtrace=60000", "maxmcode=196608", "sizemcode=256")
local c_leaf_0d  = ffi.cast("double (*)(int32_t, const int32_t *)", leafPtrs[1])
local c_leaf_1d  = ffi.cast("double (*)(int32_t, const int32_t *, double)", leafPtrs[2])
local c_leaf_2d  = ffi.cast("double (*)(int32_t, const int32_t *, double, double)", leafPtrs[3])
local c_leaf_4d  = ffi.cast("double (*)(int32_t, const int32_t *, double, double, double, double)", leafPtrs[4])
local c_leaf_0b  = ffi.cast("int32_t (*)(int32_t, const int32_t *)", leafPtrs[5])
local c_leaf_s1d = ffi.cast("double (*)(int32_t, double)", leafPtrs[6])
local c_leaf_s2d = ffi.cast("double (*)(int32_t, double, double)", leafPtrs[7])
local c_leaf_s3d = ffi.cast("double (*)(int32_t, double, double, double)", leafPtrs[8])
local c_leaf_v1d = ffi.cast("int32_t (*)(int32_t, const int32_t *, double)", leafPtrs[9])
local c_leaf_v2d = ffi.cast("int32_t (*)(int32_t, const int32_t *, double, double)", leafPtrs[10])
local c_leaf_v3d = ffi.cast("int32_t (*)(int32_t, const int32_t *, double, double, double)", leafPtrs[11])
local c_leaf_v1b = ffi.cast("int32_t (*)(int32_t, const int32_t *, int32_t)", leafPtrs[12])

-- Leaf wrapper factories: stay 100% inside LuaJIT traces (zero NYI C-call aborts).
-- Uses select("#", ...) so explicit nil args (e.g. obj:getX(nil)) and >2 extra args
-- deopt cleanly to fb(...) with zero lost arguments.
local function mkleaf(kind, leafId, fb)
	if kind == 0 then
		return function(self, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata" then
				local r = c_leaf_0d(leafId, self)
				if r == r then return r end
			end
			return fb(self, ...)
		end
	elseif kind == 1 then
		return function(self, a0, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata" and nat_type(a0) == "number" then
				local r = c_leaf_1d(leafId, self, a0)
				if r == r then return r end
			end
			return fb(self, a0, ...)
		end
	elseif kind == 2 then
		return function(self, a0, a1, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata"
				and nat_type(a0) == "number" and nat_type(a1) == "number" then
				local r = c_leaf_2d(leafId, self, a0, a1)
				if r == r then return r end
			end
			return fb(self, a0, a1, ...)
		end
	elseif kind == 4 then
		return function(self, a0, a1, a2, a3, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata"
				and nat_type(a0) == "number" and nat_type(a1) == "number"
				and nat_type(a2) == "number" and nat_type(a3) == "number" then
				local r = c_leaf_4d(leafId, self, a0, a1, a2, a3)
				if r == r then return r end
			end
			return fb(self, a0, a1, a2, a3, ...)
		end
	elseif kind == 5 then
		return function(self, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata" then
				local r = c_leaf_0b(leafId, self)
				if r == 1 then return true end
				if r == 0 then return false end
			end
			return fb(self, ...)
		end
	elseif kind == 6 then
		return function(a0, ...)
			if nat_select("#", ...) == 0 and nat_type(a0) == "number" then
				local r = c_leaf_s1d(leafId, a0)
				if r == r then return r end
			end
			return fb(a0, ...)
		end
	elseif kind == 7 then
		return function(a0, a1, ...)
			if nat_select("#", ...) == 0 and nat_type(a0) == "number" and nat_type(a1) == "number" then
				local r = c_leaf_s2d(leafId, a0, a1)
				if r == r then return r end
			end
			return fb(a0, a1, ...)
		end
	elseif kind == 8 then
		return function(a0, a1, a2, ...)
			if nat_select("#", ...) == 0 and nat_type(a0) == "number"
				and nat_type(a1) == "number" and nat_type(a2) == "number" then
				local r = c_leaf_s3d(leafId, a0, a1, a2)
				if r == r then return r end
			end
			return fb(a0, a1, a2, ...)
		end
	elseif kind == 9 then
		return function(self, a0, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata" and nat_type(a0) == "number" then
				if c_leaf_v1d(leafId, self, a0) >= 0 then return end
			end
			return fb(self, a0, ...)
		end
	elseif kind == 10 then
		return function(self, a0, a1, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata"
				and nat_type(a0) == "number" and nat_type(a1) == "number" then
				if c_leaf_v2d(leafId, self, a0, a1) >= 0 then return end
			end
			return fb(self, a0, a1, ...)
		end
	elseif kind == 11 then
		return function(self, a0, a1, a2, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata"
				and nat_type(a0) == "number" and nat_type(a1) == "number" and nat_type(a2) == "number" then
				if c_leaf_v3d(leafId, self, a0, a1, a2) >= 0 then return end
			end
			return fb(self, a0, a1, a2, ...)
		end
	elseif kind == 12 then
		return function(self, a0, ...)
			if nat_select("#", ...) == 0 and nat_type(self) == "userdata" and nat_type(a0) == "boolean" then
				if c_leaf_v1b(leafId, self, a0 and 1 or 0) >= 0 then return end
			end
			return fb(self, a0, ...)
		end
	end
	return fb
end
local nat_tostring = nat.tostring
local nat_tonumber = nat.tonumber
local nat_getmetatable = nat.getmetatable
local nat_pairs = nat.pairs
local nat_ipairs = nat.ipairs
local nat_next = nat.next
local nat_sub = nat.string.sub
local nat_byte = nat.string.byte
local nat_find = nat.string.find
local nat_upper = nat.string.upper
local nat_lower = nat.string.lower
local nat_reverse = nat.string.reverse
local nat_match = nat.string.match
local nat_gsub = nat.string.gsub
local nat_char = nat.string.char
local nat_format = nat.string.format
local nat_tremove = nat.table.remove
local nonascii = nat.pznonascii


local function protofn(f)
	local i = nat.debug.getinfo(f, "Su")
	-- Parameter names, comma separated: the game sends an action's arguments to the server by them.
	local names = ""
	for k = 1, i.nparams do
		names = names .. (k > 1 and "," or "") .. (nat.debug.getlocal(f, k) or "?")
	end
	return i.source, i.linedefined, i.nparams, names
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
		local i = nat.debug.getinfo(k, "Snlf")
		if i == nil then break end
		local jfId = i.func and pzjfid(i.func)
		if jfId ~= nil then
			n = n + 1
			frames[n] = {what = "J", jfid = jfId}
		elseif i.what == "C" then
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

-- Forward declarations for internal bridge C-closure tables checked by snapshot().
local foreignDispatch = {}
local defaultMt

local function isInternalC(fn)
	return fn == gcfn or fn == pzjfid
		or (defaultMt ~= nil and (fn == defaultMt.classidx or fn == defaultMt.classset))
		or fn == foreignDispatch.fzidx or fn == foreignDispatch.fzset
end

-- Call-stack snapshot for Coroutine.getCallFrame/getCallframeTop/getCurrentStackTrace.
-- co == nil walks the currently executing thread (starting above snapshot() at k = 2);
-- co ~= nil walks another thread (suspended or parent coroutine, starting at k = 0).
-- i = 1 is the innermost real frame (JavaFunction, C, or Lua). maxn <= 0 means "all".
local function snapshot(co, maxn, keepLocals)
	local out = {top = 0}
	local k = co ~= nil and 0 or 2
	local n = 0
	while true do
		local i
		if co ~= nil then
			i = nat.debug.getinfo(co, k, "Snlf")
		else
			i = nat.debug.getinfo(k, "Snlf")
		end
		if i == nil then break end
		local jfId = i.func and pzjfid(i.func)
		if jfId ~= nil then
			n = n + 1
			out[n] = {what = "J", jfid = jfId}
			if maxn > 0 and n >= maxn then break end
		elseif i.what == "C" then
			if not isInternalC(i.func) then
				n = n + 1
				out[n] = {what = "C", name = i.name}
				if maxn > 0 and n >= maxn then break end
			end
		elseif nat.string.find(i.short_src, "bridge.lua") == nil then
			n = n + 1
			local f = {what = "Lua", src = i.source, short = i.short_src,
				name = i.name, line = i.currentline, func = i.func}
			if keepLocals then
				local lnames, lvalues = {}, {}
				local lc = 0
				local li = 1
				while true do
					local name, value
					if co ~= nil then
						name, value = nat.debug.getlocal(co, k, li)
					else
						name, value = nat.debug.getlocal(k, li)
					end
					if name == nil then break end
					if nat.string.sub(name, 1, 1) ~= "(" then
						lc = lc + 1
						lnames[lc] = name
						lvalues[lc] = value
					end
					li = li + 1
				end
				f.lnames = lnames
				f.lvalues = lvalues
			end
			out[n] = f
			if maxn > 0 and n >= maxn then break end
		end
		k = k + 1
	end
	out.top = n
	return out
end

local function costatus(co) return nat.coroutine.status(co) end

local function tostr(v) return nat.tostring(v) end

-- Foreign KahluaTable front tables (Task 11): a real Lua table per Java object,
-- reading/writing through the object's rawget/rawset via the fzidx/fzset C closures.
local hasForeign = false
local foreignTables = setmetatable({}, { __mode = "v" })
local function newForeignFront(id)
	hasForeign = true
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

-- Stock fallback for non-ASCII string arguments (Kahlua StringLib is UTF-16).
-- nonascii() is a JIT-recorded O(1) bit check on GCstr->reserved & 0x80 (patch 0005),
-- so ASCII calls compile straight through without aborting traces.
local function strshim1(name, nativefn)
	return function(s)
		if nonascii(s) then return slot.string[name](s) end
		return nativefn(s)
	end
end

local function subshim(s, i, j)
	if nonascii(s) then
		if j == nil then return slot.string.sub(s, i) end
		return slot.string.sub(s, i, j)
	end
	if j == nil then return nat_sub(s, i) end
	return nat_sub(s, i, j)
end

local function byteshim(s, i, j)
	if nonascii(s) then
		if i == nil then return slot.string.byte(s) end
		if j == nil then return slot.string.byte(s, i) end
		return slot.string.byte(s, i, j)
	end
	if i == nil then return nat_byte(s) end
	if j == nil then return nat_byte(s, i) end
	return nat_byte(s, i, j)
end

local function strshim(name, nativefn)
	return function(s, ...)
		if nonascii(s) then
			return slot.string[name](s, ...)
		end
		return nativefn(s, ...)
	end
end

local function charshim(...)
	local n = nat_select("#", ...)
	for i = 1, n do
		local v = nat_select(i, ...)
		if nat_type(v) ~= "number" or v ~= nat.math.floor(v) or v > 127 or v < 0 then
			return slot.string.char(...)
		end
	end
	return nat_char(...)
end

local function formatshim(fmt, ...)
	for i = 1, nat_select("#", ...) do
		local a = nat_select(i, ...)
		local t = nat_type(a)
		if t ~= "string" and t ~= "number" and t ~= "boolean" and t ~= "nil" then
			return slot.string.format(fmt, ...)
		end
	end
	return nat_format(fmt, ...)
end

-- Patch 0005 formats all numbers (including NaN/Infinity) in Java/Kahlua format natively
-- inside LuaJIT's lj_strfmt_wfnum, and patch 0006 inherits __tostring through metatables.
-- Only Java userdata need to cross back to Java's Object.toString().
local function tostringshim(v)
	if nat_type(v) == "userdata" then
		return slot.tostring(v)
	end
	return nat_tostring(v)
end

-- D11: Kahlua has no hex strings in tonumber without a base ("0x10" -> nil).
-- Byte loop instead of string.find pattern so LuaJIT compiles tonumber() calls.
local function ishex(s)
	local n = #s
	if n < 2 then return false end
	local i = 1
	while i <= n do
		local b = nat_byte(s, i)
		if b ~= 32 and (b < 9 or b > 13) then break end
		i = i + 1
	end
	if i + 1 > n then return false end
	local b = nat_byte(s, i)
	if b == 43 or b == 45 then
		i = i + 1
		if i + 1 > n then return false end
	end
	if nat_byte(s, i) ~= 48 then return false end
	local x = nat_byte(s, i + 1)
	return x == 120 or x == 88
end

local function tonumbershim(v, base)
	if base == nil and nat_type(v) == "string" and ishex(v) then
		return nil
	end
	return nat_tonumber(v, base)
end

local function buildString()
	local t = {}
	for k, v in nat_pairs(nat.string) do t[k] = v end
	t.dump = nil
	t.sub = subshim
	t.len = nat.string.len   -- D4: #s already counts UTF-16 units in patch 0005
	t.byte = byteshim
	t.reverse = strshim1("reverse", nat_reverse)
	t.upper = strshim1("upper", nat_upper)
	t.lower = strshim1("lower", nat_lower)
	t.find = strshim("find", nat_find)
	t.match = strshim("match", nat_match)
	t.gsub = strshim("gsub", nat_gsub)
	t.char = charshim
	t.format = formatshim
	t.contains = function(s, sub)
		if nat_type(s) ~= "string" or nat_type(sub) ~= "string" then
			return slot.scratch.string.contains(s, sub)
		end
		return nat_find(s, sub, 1, true) ~= nil
	end
	t.sort = slot.scratch.string.sort
	t.split = slot.scratch.string.split
	t.trim = function(s)
		if nat_type(s) ~= "string" or nonascii(s) then
			return slot.scratch.string.trim(s)
		end
		local len = #s
		if len == 0 then return s end
		local i = 1
		while i <= len and nat_byte(s, i) <= 32 do i = i + 1 end
		if i > len then return "" end
		local j = len
		while j >= i and nat_byte(s, j) <= 32 do j = j - 1 end
		if i == 1 and j == len then return s end
		return nat_sub(s, i, j)
	end
	t.__index = t
	return t
end

local function buildTable()
	local t = {}
	for k, v in nat_pairs(nat.table) do t[k] = v end
	t.wipe = function(tbl)
		if nat_type(tbl) ~= "table" then return slot.scratch.table.wipe(tbl) end
		if hasForeign then
			local mt = nat_getmetatable(tbl)
			if mt ~= nil and mt.__pzforeign ~= nil then return slot.scratch.table.wipe(tbl) end
		end
		tabclear(tbl)
	end
	t.isempty = function(tbl)
		if nat_type(tbl) ~= "table" then return slot.scratch.table.isempty(tbl) end
		if hasForeign then
			local mt = nat_getmetatable(tbl)
			if mt ~= nil and mt.__pzforeign ~= nil then return slot.scratch.table.isempty(tbl) end
		end
		return nat_next(tbl) == nil
	end
	t.newarray = slot.scratch.table.newarray
	t.iter = slot.scratch.table.iter
	t.ipairs = nat_ipairs
	t.pairs = nat_pairs
	t.foreach = nil
	t.foreachi = nil
	t.getn = nil
	t.maxn = nil
	t.move = nil
	t.clear = nil
	t.remove = function(a, b)
		if b == nil and nat_next(a) == nil then return nil end
		if b == nil then return nat_tremove(a) end
		return nat_tremove(a, b)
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
	g.pznonascii = nil
	-- D1 insertion order is built directly into LuaJIT's lj_tab_next / BC_ITERN / vm_next
	-- (patch 0003), so native pairs() is both insertion-ordered and 100% JIT-compiled.
	local pf = function(t)
		if hasForeign then
			local mt = nat_getmetatable(t)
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
		end
		return nat_pairs(t)
	end
	local fi = function(t)
		if hasForeign then
			local mt = nat_getmetatable(t)
			if mt ~= nil and mt.__pzforeign ~= nil then
				local i = 0
				return function()
					i = i + 1
					local v = t[i]
					if v == nil then return nil end
					return i, v
				end, t, 0
			end
		end
		return nat_ipairs(t)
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

defaultMt = classDefaultMt()
-- stock Kahlua resolves (5):intValue() through __classmetatables[Double.class]; same dispatcher
nat.debug.setmetatable(0, {__index = defaultMt.__index})

-- Userdata whose __gc ran. A script can still get one out of a weak-keyed table (and keep it), so its Java
-- object is released only once it has left this table too.
local dead = nat.setmetatable({}, {__mode = "k"})

return {
	defaultMt = defaultMt,
	gcfn = gcfn,
	dead = dead,
	protofn = protofn,
	tableget = tableget,
	tableset = tableset,
	tabclear = tabclear,
	errcap = errcap,
	snapshot = snapshot,
	costatus = costatus,
	tostr = tostr,
	foreignTables = foreignTables,
	foreignDispatch = foreignDispatch,
	newForeignFront = newForeignFront,
	mkleaf = mkleaf,
	nat = nat,
	slot = slot,
	rebuild = rebuild,
}
