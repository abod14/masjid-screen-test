#!/usr/bin/env python3
"""يحوّل ملف GeoNames (cities500.txt) من stdin إلى ملف مضغوط صغير للتطبيق.
الأعمدة الناتجة (مفصولة بـ tab): الاسم اللاتيني، الاسم العربي، رمز الدولة، خط العرض، خط الطول، المنطقة الزمنية، السكان
مرتّبة من الأكبر سكانًا للأصغر."""
import re
import sys

AR = re.compile(r'[؀-ۿ]')
rows = []
for line in sys.stdin:
    p = line.rstrip('\n').split('\t')
    if len(p) < 18:
        continue
    name = p[2] or p[1]
    tz = p[17]
    if not tz or not name:
        continue
    try:
        lat = float(p[4])
        lng = float(p[5])
        pop = int(p[14] or 0)
    except ValueError:
        continue
    ar = ''
    cands = [a for a in p[3].split(',') if AR.search(a)]
    if cands:
        ar = min(cands, key=len)
    clean = lambda s: s.replace('\t', ' ').replace('\n', ' ')
    rows.append((pop, clean(name), clean(ar), p[8], '%.4f' % lat, '%.4f' % lng, tz))

rows.sort(key=lambda r: -r[0])
out = sys.stdout
for pop, name, ar, cc, lat, lng, tz in rows:
    out.write('\t'.join([name, ar, cc, lat, lng, tz, str(pop)]) + '\n')
