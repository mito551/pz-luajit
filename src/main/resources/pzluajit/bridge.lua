-- Lua side of the Java bridge. Runs with two chunk arguments: the dispatch
-- upcall (int id, ... -> true, results... | false, message) and the userdata
-- __gc stub (userdata -> 0). Returns tables the Java side refs in the registry.

local dispatch, gcfn = ...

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
	local i = debug.getinfo(f, "Su")
	return i.source, i.linedefined, i.nparams
end

return {
	wrap = wrap,
	wf = wf,
	jfids = jfids,
	udw = udw,
	defaultMt = {__gc = gcfn},
	fwd = fwd,
	protofn = protofn,
	tableget = function(t, k) return t[k] end,
	tableset = function(t, k, v) t[k] = v end,
}
