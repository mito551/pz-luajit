-- expect: same
return os.date('%Y-%m-%d', 0), os.time({year=2000, month=6, day=15, hour=0, min=30, sec=15})
