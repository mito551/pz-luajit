-- expect: same
local A = setmetatable({}, {__len = function() return 7 end})
return #A
