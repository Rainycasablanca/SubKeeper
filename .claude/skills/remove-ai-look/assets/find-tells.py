#!/usr/bin/env python3
"""Points at the places in source code that make an interface look AI-generated. Suggestions, not errors: look at each one.

usage: python3 find-tells.py src/ [more files or folders]
Reads html, css, scss, jsx, tsx, vue, svelte, astro, swift, kt and dart. The number in front is the pass of the skill.
"""
import collections, os, re, sys

KINDS = ('.html', '.css', '.scss', '.jsx', '.tsx', '.vue', '.svelte', '.astro', '.swift', '.kt', '.dart')
SKIP = {'node_modules', '.git', 'dist', 'build', '.next', 'Pods', 'DerivedData'}

# pass, what it is, pattern, what to do
LINES = [
    (2, '偏蓝的默认灰', r'#(?:f8fafc|f1f5f9|e2e8f0|cbd5e1)\b|\b(?:bg|border)-slate-\d+', '换成中性灰，选中的底要看得出来'),
    (2, '默认的靛紫色', r'#(?:6366f1|4f46e5|8b5cf6|7c3aed|a855f7)\b|\b(?:bg|text|from|via|to|border)-(?:indigo|violet|purple)-\d+', '用产品自己的颜色；没有就用近黑'),
    (4, '通用图标', r'\b(?:LayoutGrid|LayoutDashboard|DollarSign|Sparkles|Rocket|Zap)\b|["\'](?:sparkles|square\.grid\.2x2|dollarsign\.circle|bolt\.fill)["\']|\bIcons\.\w+\.(?:AutoAwesome|Dashboard|AttachMoney)\b', '换成说得出意思的'),
    (4, '表情当图标', r'[\U0001F300-\U0001FAFF\u2728\u26A1\u2B50]', '用同一套线条图标，或者不用'),
    (5, '渐变字', r'\bbg-clip-text\b|background-clip:\s*text', '用实色'),
    (5, '全大写加宽字距的小标题', r'\buppercase\b[^"\']*\btracking-wid|\btracking-wid\w+\b[^"\']*\buppercase\b|text-transform:\s*uppercase|\.textCase\(\.uppercase\)', '正常写法，13px，颜色加深'),
    (5, '太浅的字', r'\btext-(?:gray|slate|zinc|neutral|stone)-(?:300|400)\b', '次要文字的对比度至少 5.5:1'),
    (5, '悬停放大', r'\bhover:scale-1\d\d\b|:hover[^}]*scale\(1\.\d', '换成底色变化'),
]
# only in what people read
WORDS = [
    (5, '破折号', r'—', '拆成两句，或者直接删掉'),
    (5, '内部编号', r'\b[A-Z]{2,5}-\d{2,6}\b', '换成人话：它是什么、属于哪一类'),
    (5, '凑数的说明', r'\bvs\.? last (?:month|week|year)\b|较上[月周]|同比上[月周]', '箭头加数字就够'),
    (5, '套话', r'一目了然|一站式|轻松(?:管理|掌握|搞定)|赋能|无缝|\b(?:seamless(?:ly)?|effortless(?:ly)?|unlock|elevate|supercharge)\b', '说具体的事，说不出就删'),
]


def luminance(hexa):
    def part(i): v = int(hexa[i:i + 2], 16) / 255; return v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4
    return .2126 * part(0) + .7152 * part(2) + .0722 * part(4)


def readable(line, kind):
    """What of a line is shown to people: text between tags, and strings with a space or a CJK letter in them."""
    if kind in ('.css', '.scss') or line.lstrip().startswith(('//', '/*', '*', '<!--', '#')): return ''
    texts = re.findall(r'>([^<>{}]+)<', line) + re.findall(r'"([^"]*)"', line) + re.findall(r"'([^']*)'", line)
    return ' | '.join(t for t in texts if re.search(r'\s\S|[\u4e00-\u9fff]|—|^[A-Z]{2,5}-\d', t.strip()))


def check(path):
    kind = os.path.splitext(path)[1]
    found, radii, pills = [], collections.Counter(), 0
    for number, line in enumerate(open(path, encoding='utf-8', errors='replace'), 1):
        if len(line) > 4000: continue
        for step, name, pattern, advice in LINES:
            if m := re.search(pattern, line): found.append((step, number, name, m.group(0).strip()[:40], advice))
        shown = readable(line, kind)
        for step, name, pattern, advice in WORDS:
            if m := re.search(pattern, shown, re.I if name == '套话' else 0): found.append((step, number, name, m.group(0)[:40], advice))
        # text that is too pale on white; near white itself is meant for dark grounds
        for colour in re.findall(r'(?<![-\w])color:\s*#([0-9a-f]{6})\b', line, re.I):
            contrast = 1.05 / (luminance(colour.lower()) + .05)
            if 1.7 < contrast < 4.5: found.append((5, number, '太浅的字', f'#{colour}，白底上 {contrast:.1f}:1', '次要文字的对比度至少 5.5:1'))
        radii.update(re.findall(r'(?<![-\w])border-radius:\s*(\d+)px|\brounded-(md|lg|xl|2xl)\b|cornerRadius:\s*(\d+)|RoundedCornerShape\((\d+)\.dp', line))
        pills += len(re.findall(r'\brounded-full\b|border-radius:\s*(?:99+px|100px|50rem)|\bCapsule\(\)', line))
    values = collections.Counter({next(filter(None, r)): n for r, n in radii.items()})
    if len(values) == 1 and sum(values.values()) >= 5: found.append((2, 0, '所有东西同一个圆角', f'{next(iter(values))}，用了 {sum(values.values())} 次', '大东西大圆角，里外同心'))
    if pills >= 4: found.append((5, 0, '到处是胶囊', f'{pills} 处', '数字直接写，状态用小圆角标签'))
    return found


def main(places):
    files = []
    for place in places:
        if os.path.isfile(place): files.append(place)
        for folder, inside, names in os.walk(place):
            inside[:] = [d for d in inside if d not in SKIP]
            files += [os.path.join(folder, n) for n in names if n.endswith(KINDS)]
    total = collections.Counter()
    for path in sorted(files):
        for step, number, name, what, advice in sorted(check(path)):
            print(f"{step}  {path}{f':{number}' if number else ''}  {name}（{what}）→ {advice}")
            total[f'{step} {name}'] += 1
    print(f"\n{len(files)} 个文件，{sum(total.values())} 处" + ('：' + '，'.join(f'{k[2:]} {n}' for k, n in total.most_common()) if total else ''))


if __name__ == '__main__':
    if len(sys.argv) < 2: sys.exit(__doc__)
    main(sys.argv[1:])
