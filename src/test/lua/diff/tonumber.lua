-- expect: same
return tonumber(' 10 '), tonumber('1e2'), tonumber('abc'), tonumber('101', 2), tonumber('ff', 16), tonumber('10'), tonumber('')
