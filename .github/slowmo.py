"""Prepares a CI checkout for filming. Never commit the result.

Simulators on CI machines draw only a few frames per second, so motion cannot be judged from an ordinary recording.
After this script the app understands two launch arguments:
  -slowmo 8          every animation and every pause takes eight times as long
  -recordFrames YES  the app photographs its own window as often as it can, into tmp/frames
"""
import os, pathlib, re, sys

# It rewrites the sources in place, so it only runs on CI, or on a copy when told so.
if not os.environ.get("CI") and "--copy" not in sys.argv:
    sys.exit("This rewrites the sources. Run it on a copy, with --copy.")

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
    text = re.sub(r"(Keyframe\([^\n]*duration: [\d.]+)", r"\1 * slowFactor", text)
    text = re.sub(r"(spring: \.init\(response: [\d.]+)", r"\1 * slowFactor", text)
    # The gentle sway of a card runs on the clock.
    text = text.replace("date.timeIntervalSince(began)", "date.timeIntervalSince(began) / slowFactor")
    path.write_text(text)


def replace(path, old, new):
    text = path.read_text()
    assert text.count(old) == 1, (path, old)
    path.write_text(text.replace(old, new))


replace(root / "DesignSystem/Theme.swift", "Task.sleep(for: .seconds(seconds))", "Task.sleep(for: .seconds(seconds * slowFactor))")
replace(root / "App/SubKeeperApp.swift", "ExchangeRateStore.bootstrapFallbackRates()",
        "ExchangeRateStore.bootstrapFallbackRates()\n        FrameRecorder.startIfRequested()")
with (root / "App/SubKeeperApp.swift").open("a") as app:
    app.write("""
let slowFactor: Double = max(UserDefaults.standard.double(forKey: "slowmo"), 1)

func paced(_ animation: Animation) -> Animation { animation.speed(1 / slowFactor) }

@MainActor
final class FrameRecorder: NSObject {
    private static var shared: FrameRecorder?
    private let folder = FileManager.default.temporaryDirectory.appending(path: "frames")
    private let queue = DispatchQueue(label: "frames")
    private var link: CADisplayLink?
    private var index = 0

    static func startIfRequested() {
        guard UserDefaults.standard.bool(forKey: "recordFrames") else { return }
        shared = FrameRecorder()
        shared?.start()
    }

    private func start() {
        try? FileManager.default.removeItem(at: folder)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        link = CADisplayLink(target: self, selector: #selector(tick))
        link?.add(to: .main, forMode: .common)
    }

    @objc private func tick() {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        guard let window = scenes.flatMap({ $0.windows }).first(where: { $0.isKeyWindow }) else { return }
        // Milliseconds on the slowed clock, so the file name is the moment in the animation.
        let time = Int(CACurrentMediaTime() * 1000 / slowFactor)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 2
        format.opaque = true
        let image = UIGraphicsImageRenderer(bounds: window.bounds, format: format).image { _ in
            window.drawHierarchy(in: window.bounds, afterScreenUpdates: false)
        }
        index += 1
        let file = folder.appending(path: String(format: "%05d-%d.jpg", index, time))
        queue.async { try? image.jpegData(compressionQuality: 0.9)?.write(to: file) }
    }
}
""")
print(f"{count} animations can be slowed down")
