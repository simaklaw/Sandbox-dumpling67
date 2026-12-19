#!/usr/bin/env python3
"""Проверка data/segments.json: формат рядов и проходимость. Запуск: python3 tools/validate_segments.py data/segments.json"""
import json, sys
d = json.load(open(sys.argv[1] if len(sys.argv) > 1 else 'data/segments.json', encoding='utf-8'))
bad = 0
for s in d['segments']:
    prev_free = {0, 1, 2}
    for i, r in enumerate(s['rows']):
        if len(r) != 3 or set(r) - set('.CTLHB'):
            print(s['id'], i, 'неверный ряд', r); bad += 1; continue
        free = {k for k, c in enumerate(r) if c != 'T'}
        if not free: print(s['id'], i, 'все полосы заблокированы'); bad += 1
        # достижимость: хотя бы одна свободная полоса в пределах 1 шага от свободных предыдущего ряда
        reach = {k for k in free if any(abs(k - p) <= 1 for p in prev_free)}
        if not reach: print(s['id'], i, 'недостижимо за одну смену полосы'); bad += 1; reach = free
        prev_free = reach
print('ошибок:', bad); sys.exit(1 if bad else 0)
