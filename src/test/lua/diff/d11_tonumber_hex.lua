-- expect: same
return tonumber('0x10'), tonumber(' -0X1f'), tonumber('10', 16), tonumber(16), tonumber('0.5')
