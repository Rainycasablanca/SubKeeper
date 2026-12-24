import XCTest

/// Real touches on the running app: taps, swipes and drags, with a picture after each step.
/// The app is built and installed by the workflow; this only drives it.
@MainActor
final class Touch: XCTestCase {
    private let app = XCUIApplication(bundleIdentifier: "com.subkeeper.app")
    private var part = ""
    private var count = 0

    // MARK: - Tests

    /// Asks to delete something again and again, and always changes its mind.
    func testAsk() {
        let atOnce = ProcessInfo.processInfo.environment["ASK_AT_ONCE"] == "YES"
        start("ask", extra: atOnce ? ["-askAtOnce", "YES"] : [])
        button("订阅").tap()
        wait(2)
        var (round, asked, missed, noMenu) = (0, 0, 0, 0)
        let until = Date().addingTimeInterval(840)
        while Date() < until {
            round += 1
            starting(round % 2 == 0 ? "健身房" : "Keep").press(forDuration: 1.2)
            let delete = button("删除")
            if delete.waitForExistence(timeout: 6) {
                delete.tap()
                let question = app.staticTexts.matching(NSPredicate(format: "label CONTAINS '删除后无法恢复'")).firstMatch
                if question.waitForExistence(timeout: 15) { asked += 1 } else {
                    missed += 1
                    picture("missed-\(round)", after: 0)
                }
            } else { noMenu += 1 }
            note("atOnce \(atOnce) round \(round) asked \(asked) missed \(missed) noMenu \(noMenu)")
            // Anywhere outside takes it back.
            point(200, 75).tap()
            wait(1.2)
            if button("返回").exists { button("返回").tap(); wait(1.8) }
        }
        XCTAssertEqual(missed, 0, "\(missed) of \(round) questions never came")
    }

    private func note(_ line: String) {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent("touch")
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let file = folder.appendingPathComponent("rounds.txt")
        let old = (try? String(contentsOf: file, encoding: .utf8)) ?? ""
        try? (old + "\(Date()) \(line)\n").write(to: file, atomically: true, encoding: .utf8)
    }

    func test1Overview() {
        start("overview")
        let title = text("本月还要付"), top = title.frame.minY
        picture("start", after: 0)

        let bars = any("每月支出"), before = bars.value as? String
        let row = bars.frame
        drag((row.minX + 20, row.midY + 10), (row.maxX - 12, row.midY + 10), hold: 0.4)
        picture("bars-dragged", after: 0.8)
        XCTAssertNotEqual(bars.value as? String, before, "sliding across the bars picks another month")
        XCTAssertEqual(title.frame.minY, top, accuracy: 3)

        let shelf = starting("iCloud+").frame
        drag((shelf.maxX - 10, shelf.midY), (shelf.minX - 100, shelf.midY))
        picture("shelf-swiped", after: 1.2)
        XCTAssertLessThan(starting("iCloud+").frame.minX, shelf.minX - 60, "the shelf follows a swipe")
    }

    /// With large text the pages are longer than the screen, as they are on a small phone.
    func test1Scrolling() {
        start("scrolling", largeText: true)
        let title = text("本月还要付"), top = title.frame.minY
        let bars = any("每月支出").frame
        drag((bars.midX, bars.midY), (bars.midX + 6, bars.midY - 240))
        picture("from-the-bars", after: 1)
        XCTAssertLessThan(title.frame.minY, top - 15, "a finger that starts on the bars can still scroll")
        button("总览").tap()
        picture("tab-tapped-again", after: 1.4)
        XCTAssertEqual(title.frame.minY, top, accuracy: 3, "tapping the current tab goes back to the top")

        button("日历").tap()
        wait(1.8)
        // Back to a month that needs six rows.
        let calendar = Calendar(identifier: .gregorian), now = calendar.dateInterval(of: .month, for: Date())!.start
        let back = (0..<12).first { back in
            let month = calendar.date(byAdding: .month, value: -back, to: now)!
            return (calendar.component(.weekday, from: month) + 5) % 7 + calendar.range(of: .day, in: .month, for: month)!.count > 35
        } ?? 0
        for _ in 0..<back { button("上个月").tap(); wait(1) }
        picture("long-month", after: 1)
        // It still fits, so the page only gives way and springs back. The recording shows that.
        let chosen = day, shown = month
        drag((200, 460), (206, 220))
        picture("from-a-day", after: 1)
        XCTAssertEqual(day, chosen, "scrolling doesn't pick a day")
        XCTAssertEqual(month, shown, "scrolling doesn't turn the month")
    }

    func test2Detail() {
        start("detail")
        open("iCloud+")
        picture("open", after: 1.5)

        let x = app.frame.midX, y: CGFloat = 245
        drag((x, y), (x + 110, y + 10), hold: 1)
        picture("turned-and-let-go", after: 1.6)

        let name = text("iCloud+ 200GB"), top = name.frame.minY
        drag((x, y), (x, y - 190))
        XCTAssertLessThan(name.frame.minY, top - 60, "a finger that starts on the icon can still scroll")
        picture("scrolled-from-the-icon", after: 1)
        drag((x, 520), (x, 800))
        picture("back-at-the-top", after: 1.6)

        point(x, y).tap()
        picture("tapped", after: 1)

        drag((4, 480), (70, 484), velocity: .slow, hold: 0.3)
        picture("pulled-a-little", after: 1.2)
        XCTAssert(button("编辑").exists, "a short pull doesn't close the page")

        drag((4, 480), (320, 500))
        picture("pulled-back", after: 1.5)
        XCTAssertFalse(button("编辑").exists, "a long pull from the edge closes the page")

        open("Netflix")
        button("返回").tap()
        picture("closed-with-the-button", after: 1.5)
        XCTAssertFalse(button("编辑").exists)
    }

    func test3Pause() {
        start("pause")
        open("iCloud+")
        drag((200, 700), (200, 200))
        wait(0.8)
        button("暂停").tap()
        picture("paused", after: 1)
        button("返回").tap()
        picture("on-the-way-home", after: 0.15)
        picture("home", after: 1.4)
        XCTAssertFalse(starting("iCloud+").exists, "a paused subscription leaves the overview")

        button("订阅").tap()
        wait(1.5)
        for _ in 0..<4 { drag((200, 650), (200, 200), velocity: .fast) }
        picture("list-end", after: 1)
        XCTAssert(starting("iCloud+").exists)
        starting("iCloud+").tap()
        picture("paused-detail", after: 1.6)
        button("返回").tap()
        picture("back-in-the-list", after: 1.4)
    }

    func test4Calendar() {
        start("calendar")
        button("日历").tap()
        picture("start", after: 1.6)
        let first = month
        drag((330, 420), (90, 424))
        picture("next-month", after: 1.6)
        let second = month
        XCTAssertNotEqual(first, second, "a swipe turns the month")
        XCTAssert(day.hasPrefix(second), "the day below belongs to the new month: \(day)")
        drag((90, 420), (330, 424))
        wait(1)
        XCTAssertEqual(month, first, "and back again")
        drag((90, 420), (330, 424), velocity: .fast)
        picture("month-before", after: 1.4)
        XCTAssertNotEqual(month, first)
        let chosen = day
        drag((230, 420), (200, 420), velocity: .slow, hold: 0.3)
        picture("moved-a-little", after: 1.2)
        XCTAssertEqual(day, chosen, "the end of a drag is not a tap")
        button("今天").tap()
        picture("today", after: 1.4)
        XCTAssertEqual(month, first)

        // Two swipes in a row, the second while the first still moves.
        drag((330, 420), (90, 420), velocity: .fast)
        drag((330, 420), (90, 420), velocity: .fast)
        picture("two-swipes", after: 1.6)
        XCTAssert(day.hasPrefix(month), "the day below belongs to the month above: \(day)")
        button("今天").tap()
        wait(1.2)
        point(300, 420).tap()
        picture("day-tapped", after: 1)

        starting("Netflix", or: "Claude").tap()
        picture("detail", after: 1.6)
        button("返回").tap()
        picture("detail-closed", after: 1.4)
    }

    func test5Wallet() {
        start("wallet")
        button("订阅").tap()
        picture("start", after: 1.8)
        let list = text("信用卡").frame
        point(110, list.minY - 40).tap()
        picture("rising", after: 0.2)
        picture("card", after: 1.8)
        XCTAssert(button("编辑").exists, "tapping a card in the wallet opens it")
        point(app.frame.midX, 230).tap()
        picture("flipped", after: 1.4)
        drag((app.frame.midX, 230), (app.frame.midX - 120, 250), hold: 1)
        picture("turned-and-let-go", after: 1.6)
        button("返回").tap()
        picture("back-in-the-wallet", after: 1.8)
        XCTAssertFalse(button("编辑").exists)

        point(110, list.minY - 40).press(forDuration: 2.5)
        picture("menu-on-a-card", after: 0.8)
        point(app.frame.midX, 80).tap()
        wait(1.5)
        // A machine that is too busy takes the long press for a tap.
        if button("返回").exists { button("返回").tap(); wait(1.8) }

        // The line below does the same.
        starting("American Express").tap()
        wait(2)
        XCTAssert(button("编辑").exists)
        drag((4, 480), (320, 480))
        picture("pulled-back", after: 1.8)
        XCTAssertFalse(button("编辑").exists)
    }

    func test6Menus() {
        start("menus")
        button("订阅").tap()
        wait(1.8)
        starting("Keep").press(forDuration: 1.2)
        picture("menu", after: 0.8)
        button("暂停").tap()
        picture("paused-from-the-menu", after: 1.4)

        starting("健身房").press(forDuration: 1.2)
        wait(0.8)
        button("删除").tap()
        picture("question", after: 2.4)
        app.buttons.matching(NSPredicate(format: "label == '删除'")).allElementsBoundByIndex.last?.tap()
        picture("deleted", after: 1.6)
        XCTAssertFalse(starting("健身房").exists, "deleting takes it off the list")

        button("搜索").tap()
        wait(0.8)
        app.textFields.firstMatch.typeText("net")
        picture("search", after: 3)
        XCTAssert(starting("Netflix").exists)
        starting("Netflix").tap()
        picture("search-result-open", after: 2.4)
        XCTAssertFalse(app.keyboards.firstMatch.exists, "the keyboard leaves with the search field")
        button("返回").tap()
        picture("search-result-closed", after: 1.8)
        button("取消搜索").tap()
        picture("search-closed", after: 2.4)

        button("排序").tap()
        picture("sort-menu", after: 0.8)
        button("名称").tap()
        picture("sorted", after: 1.2)
    }

    func test7DeleteInDetail() {
        start("delete")
        open("Netflix")
        drag((200, 700), (200, 200))
        wait(0.8)
        button("删除").tap()
        picture("question", after: 1)
        app.buttons.matching(NSPredicate(format: "label == '删除'")).allElementsBoundByIndex.last?.tap()
        picture("going", after: 0.3)
        picture("gone", after: 1.6)
        XCTAssertFalse(starting("Netflix").exists)
        XCTAssertEqual(app.state, .runningForeground)
    }

    func test8Add() {
        start("add")
        button("添加订阅").tap()
        picture("catalog", after: 3)
        let field = app.searchFields.firstMatch
        field.tap()
        wait(1.5)
        field.typeText("Disney")
        picture("found", after: 2)
        starting("Disney+").tap()
        XCTAssert(app.navigationBars["添加订阅"].waitForExistence(timeout: 20), "choosing a service opens the form")
        picture("editor", after: 1.5)
        addButton.tap()
        picture("adding-1", after: 0.5)
        picture("adding-2", after: 0.5)
        picture("adding-3", after: 0.8)
        answerNotifications()
        picture("added", after: 1)
        XCTAssert(starting("Disney+").waitForExistence(timeout: 5))

        button("添加订阅").tap()
        wait(1.4)
        field.tap()
        field.typeText("百夫长")
        picture("cards-found", after: 1.2)
        starting("招商银行").tap()
        XCTAssert(app.navigationBars["添加订阅"].waitForExistence(timeout: 20), "choosing a card opens the form")
        picture("card-editor", after: 1.5)
        addButton.tap()
        for number in 1...5 { picture("card-\(number)", after: 0.4) }
        picture("card-in-the-wallet", after: 3)
        XCTAssert(starting("招商银行运通百夫长白金卡").exists, "the new card is in the list below the wallet")
    }

    /// The way back carries the same word.
    private var addButton: XCUIElement {
        app.buttons.matching(NSPredicate(format: "label == '添加'")).allElementsBoundByIndex.max { $0.frame.width < $1.frame.width } ?? button("添加")
    }

    func test9Everything() {
        start("everything")
        button("设置").tap()
        picture("settings", after: 1.4)
        starting("主题色").tap()
        wait(1.4)
        starting("玫红").tap()
        picture("theme", after: 1)
        app.navigationBars.buttons.firstMatch.tap()
        wait(0.8)
        for _ in 0..<2 { drag((200, 650), (200, 250)) }
        button("清空所有数据").tap()
        picture("clear-question", after: 1)
        button("清空").tap()
        wait(1)
        XCTAssertEqual(app.state, .runningForeground)
        button("完成").tap()
        picture("empty", after: 2)
        XCTAssert(text("所有订阅，一眼看清").exists, "after deleting everything the empty page shows")

        button("添加订阅").tap()
        picture("add-from-empty", after: 1.6)
        button("取消").tap()
        wait(1.2)
        button("设置").tap()
        wait(1.2)
        for _ in 0..<2 { drag((200, 650), (200, 250)) }
        button("载入示例数据").tap()
        wait(1)
        button("完成").tap()
        picture("samples", after: 2)
        XCTAssert(text("本月还要付").exists)

        // Impatient fingers.
        let tabs = ["总览", "日历", "订阅"].map { button($0).frame }.map { point($0.midX, $0.midY) }
        for index in [1, 2, 0, 1, 0, 2, 1, 2, 0] { tabs[index].tap() }
        picture("after-many-taps", after: 2.2)
        tabs[0].press(forDuration: 0.1, thenDragTo: tabs[2], withVelocity: .slow, thenHoldForDuration: 0.4)
        picture("dragged-along-the-bar", after: 1.8)
        XCTAssert(starting("Netflix").exists)
        tabs[0].tap()
        picture("overview-again", after: 1.8)
    }

    // MARK: - Hands and eyes

    private func start(_ name: String, largeText: Bool = false, extra: [String] = []) {
        _ = Self.neverWaitsForIdle
        continueAfterFailure = true
        part = name
        app.launchArguments = ["-appLanguage", "zh-Hans", "-seedSampleData", "YES", "-skipSplash", "YES"] + extra
        if largeText { app.launchArguments += ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryXXL"] }
        app.launch()
        XCTAssert(button("添加订阅").waitForExistence(timeout: 90), "the app doesn't come up")
        wait(3)
    }

    private func open(_ name: String) {
        starting(name).tap()
        XCTAssert(button("编辑").waitForExistence(timeout: 8), "\(name) doesn't open")
        wait(1.2)
    }

    private func button(_ label: String) -> XCUIElement { app.buttons[label].firstMatch }
    private func text(_ label: String) -> XCUIElement { app.staticTexts[label].firstMatch }
    private func any(_ label: String) -> XCUIElement { app.descendants(matching: .any)[label].firstMatch }

    private func starting(_ label: String, or other: String? = nil) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@ OR label BEGINSWITH %@", label, other ?? label)).firstMatch
    }

    /// The day whose payments are listed below the month.
    private var day: String {
        app.staticTexts.matching(NSPredicate(format: "label MATCHES %@", "[0-9]+月[0-9]+日，.*")).firstMatch.label
    }

    private var month: String {
        app.staticTexts.matching(NSPredicate(format: "label MATCHES %@", "[0-9]+月")).firstMatch.label
    }

    private func point(_ x: CGFloat, _ y: CGFloat) -> XCUICoordinate {
        app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0)).withOffset(CGVector(dx: x, dy: y))
    }

    private func drag(_ from: (CGFloat, CGFloat), _ to: (CGFloat, CGFloat), velocity: XCUIGestureVelocity = .default, hold: TimeInterval = 0) {
        point(from.0, from.1).press(forDuration: 0.03, thenDragTo: point(to.0, to.1), withVelocity: velocity, thenHoldForDuration: hold)
    }

    private func answerNotifications() {
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        let allow = springboard.buttons.matching(NSPredicate(format: "label IN {'Allow', '允许'}")).firstMatch
        guard allow.waitForExistence(timeout: 8) else { return }
        picture("notification-question", after: 0)
        allow.tap()
    }

    private func wait(_ seconds: TimeInterval) { RunLoop.current.run(until: Date().addingTimeInterval(seconds)) }

    /// Pictures land in this runner's own folder, where the workflow picks them up.
    private func picture(_ name: String, after seconds: TimeInterval) {
        wait(seconds)
        count += 1
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent("touch")
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let file = folder.appendingPathComponent(String(format: "%@-%02d-%@.jpg", part, count, name))
        try? XCUIScreen.main.screenshot().image.jpegData(compressionQuality: 0.8)?.write(to: file)
    }

    /// XCTest normally waits until nothing moves. Here something always does: things float and lean.
    private static let neverWaitsForIdle: Void = {
        guard let process: AnyClass = NSClassFromString("XCUIApplicationProcess") else { return }
        if let method = class_getInstanceMethod(process, NSSelectorFromString("waitForQuiescenceIncludingAnimationsIdle:isPreEvent:")) {
            let nothing: @convention(block) (AnyObject, Bool, Bool) -> Void = { _, _, _ in }
            method_setImplementation(method, imp_implementationWithBlock(nothing))
        }
        if let method = class_getInstanceMethod(process, NSSelectorFromString("waitForQuiescenceIncludingAnimationsIdle:")) {
            let nothing: @convention(block) (AnyObject, Bool) -> Void = { _, _ in }
            method_setImplementation(method, imp_implementationWithBlock(nothing))
        }
    }()
}
