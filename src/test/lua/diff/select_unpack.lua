-- expect: same
return select('#', select(2, 'a', 'b', 'c')), select(2, 'a', 'b', 'c'),
  unpack({10, 20, 30})
