-- expect: same
return math.abs(-0.5), math.ceil(0.5), math.floor(0.5), math.floor(-0.5), math.ceil(-0.5),
       math.sqrt(2), math.exp(1), math.log(math.exp(1)), math.pow(2, 0.5),
       math.fmod(7, 3), math.fmod(-7, 3), math.modf(3.7),
       math.max(1, 2, 3), math.min(1, 2, 3), math.pi, math.huge
