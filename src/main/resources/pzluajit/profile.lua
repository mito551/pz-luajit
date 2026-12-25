-- Sample counts by VM state and Lua call path, for LuaProfiler. Runs before rebuild() takes require away.
local profile = require("jit.profile")
local pcall, pairs, concat, gsub = pcall, pairs, table.concat, string.gsub
local MAX_PATHS = 20000
local counts, paths = {}, 0
local events = {}

-- "flush" is LuaJIT throwing away all compiled code; "abort7" an attempt it gave up, by lj_traceerr.h's number.
jit.attach(function(what, _, _, _, code)
	local k = what == "abort" and what .. tostring(code) or what
	events[k] = (events[k] or 0) + 1
end, "trace")

local function sample(th, n, vm)
	local k = vm .. " " .. profile.dumpstack(th, "plZ;", -32)
	if not counts[k] then
		if paths < MAX_PATHS then
			paths = paths + 1
		else
			k = vm .. " (other)"
		end
	end
	counts[k] = (counts[k] or 0) + n
end

-- LuaJIT ends the whole process when this callback raises an error, hence the pcall.
local function callback(th, n, vm) pcall(sample, th, n, vm) end

-- "l": compiled code notices samples at every line. The interval never elapses: LuaProfiler sends the signals.
return function() profile.start("li1000000000", callback) end,
	function() profile.stop() end,
	function()
		local out, i = {}, 0
		for k, n in pairs(counts) do
			i = i + 1
			out[i] = gsub(k, "[\r\n]", " ") .. " " .. n -- one line per path
		end
		local ev = {}
		for k, n in pairs(events) do ev[#ev + 1] = k .. "=" .. n end
		counts, paths, events = {}, 0, {}
		return concat(out, "\n"), concat(ev, " ")
	end
