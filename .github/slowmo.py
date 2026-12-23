"""Rewrites the sources of a CI checkout so that every animation runs N times slower.

Simulators on CI machines draw only a frame or two per second. Slowed down, each moment of an animation can be
photographed and checked. Never commit the result.
"""
import pathlib, re, sys

N = float(sys.argv[1])
root = pathlib.Path("SubKeeper")


def first_argument(text, start):
    """End of the argument that begins at `start`: the next comma or closing bracket on its own level."""
    depth = 0
    for i in range(start, len(text)):
        c = text[i]
        if c in "([{":
            depth += 1
        elif c in ")]}":
            if depth == 0:
                return i
            depth -= 1
        elif c == "," and depth == 0:
            return i
    raise ValueError("unbalanced")


count = 0
for path in root.rglob("*.swift"):
    text = path.read_text()
    out, pos = [], 0
    for match in re.finditer(r"(?:\bwithAnimation|\.animation)\(", text):
        if match.end() < pos:
            continue
        end = first_argument(text, match.end())
        argument = text[match.end():end]
        if re.match(r"\s*(\w+:|$)", argument):  # a schedule such as `.animation(minimumInterval:)`, not an animation
            continue
        out += [text[pos:match.end()], "paced(", argument, ")"]
        pos = end
        count += 1
    text = "".join(out) + text[pos:]
    # Keyframe tracks carry their own durations.
    text = re.sub(r"(Keyframe\([^\n]*duration: )([\d.]+)", lambda m: f"{m[1]}{float(m[2]) * N:g}", text)
    text = re.sub(r"(spring: \.init\(response: )([\d.]+)", lambda m: f"{m[1]}{float(m[2]) * N:g}", text)
    path.write_text(text)

theme = root / "DesignSystem/Theme.swift"
text = theme.read_text()
text = text.replace("Task.sleep(for: .seconds(seconds))", f"Task.sleep(for: .seconds(seconds * {N}))")
text += f"\nfunc paced(_ animation: Animation) -> Animation {{ animation.speed(1 / {N}) }}\n"
theme.write_text(text)
print(f"slowed {count} animations {N:g} times")
