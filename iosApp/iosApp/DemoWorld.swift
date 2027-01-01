#if DEBUG
import Foundation
import ObjectiveC
@preconcurrency import Shared
import UIKit

/// The invented stories of the store screenshots (docs/play/demo), for `-demoWorld <directory>`
/// (scripts/ios-screenshots.sh). Every request of the app is answered from that directory; one for anything else
/// gets a 404 and a "DemoWorld violation" log line, which fails the script. Debug builds only: the release build
/// does not contain this file's code.
final class DemoWorld: @unchecked Sendable {
    /// Set once at launch, before the first request, and never changed.
    nonisolated(unsafe) private(set) static var current: DemoWorld?

    struct DemoStory {
        let id: String
        let title: String
        let url: String?
        let author: String
        let points: Int
        let comments: Int
        let createdAt: Int
        let hasPicture: Bool

        var pictureURL: String? {
            guard hasPicture, let url, let host = URL(string: url)?.host else { return nil }
            return "https://\(host)/\(id).jpg"
        }
    }

    private static let commentedID = "9001"
    private static let openedIDs = ["9004", "9006", "9009", "9013"]
    private static let savedIDs = ["9010", "9005", "9002", "9001"]
    private static let secondsPerHour = 3600
    /// The blogs every install follows: asked for, and without posts here.
    private static let blogFeeds = StarterSources.shared.makers.map(\.feedUrl)
    private static let emptyFeed = "<feed xmlns=\"http://www.w3.org/2005/Atom\"><title>Blog</title></feed>"

    let stories: [DemoStory]
    private let directory: URL
    private let comments: [[String: Any]]
    private let now = Int(Date().timeIntervalSince1970)

    static func installIfRequested() {
        let arguments = ProcessInfo.processInfo.arguments
        guard let flag = arguments.firstIndex(of: "-demoWorld"), flag + 1 < arguments.count else { return }
        do {
            current = try DemoWorld(directory: URL(fileURLWithPath: arguments[flag + 1], isDirectory: true))
        } catch {
            fatalError("DemoWorld: \(error)")
        }
        URLSessionConfiguration.useDemoProtocol()
        NSLog("DemoWorld on")
    }

    private init(directory: URL) throws {
        self.directory = directory
        func json(_ name: String) throws -> [String: Any] {
            let data = try Data(contentsOf: directory.appendingPathComponent(name))
            return try JSONSerialization.jsonObject(with: data) as? [String: Any] ?? [:]
        }
        let now = self.now
        stories = (try json("stories.json")["stories"] as? [[String: Any]] ?? []).map { story in
            let url = story["url"] as? String ?? ""
            return DemoStory(
                id: story["id"] as? String ?? "",
                title: story["title"] as? String ?? "",
                url: url.isEmpty ? nil : url,
                author: story["author"] as? String ?? "",
                points: story["points"] as? Int ?? 0,
                comments: story["comments"] as? Int ?? 0,
                createdAt: now - (story["hoursAgo"] as? Int ?? 0) * DemoWorld.secondsPerHour,
                hasPicture: story["art"] != nil
            )
        }
        comments = try json("comments.json")["comments"] as? [[String: Any]] ?? []
    }

    /// What For you has learned from and what the Library holds. Kotlin's suspend functions are started from the
    /// main thread, one after another, so the Library keeps the order of `savedIDs`.
    @MainActor
    func seed() {
        let container = AppGraph.shared.container
        let opened = Self.openedIDs.compactMap(shared)
        let saved = Self.savedIDs.compactMap(shared)
        var steps: [Step] = opened.map { story in
            { done in container.learnerStore.record(kind: .open, story: story, completionHandler: done) }
        }
        steps += saved.map { story in
            { done in container.libraryRepository.toggleLater(story: story, on: true) { _, error in done(error) } }
        }
        run(steps[...])
    }

    private typealias Step = @Sendable (@escaping @Sendable (Error?) -> Void) -> Void

    @MainActor
    private func run(_ steps: ArraySlice<Step>) {
        guard let step = steps.first else {
            NSLog("DemoWorld seeded")
            return
        }
        let rest = steps.dropFirst()
        step { error in
            if let error { NSLog("DemoWorld violation: seeding failed: \(error)") }
            DispatchQueue.main.async { self.run(rest) }
        }
    }

    private func shared(_ id: String) -> Story? {
        stories.first { $0.id == id }.map {
            Story(
                id: $0.id,
                title: $0.title,
                url: $0.url,
                author: $0.author,
                points: Int32($0.points),
                numComments: Int32($0.comments),
                createdAtEpochSec: Int64($0.createdAt),
                storyText: nil,
                sourceId: "hn"
            )
        }
    }

    /// The body and content type for `url`; nil when it is not part of the invented world.
    func answer(_ url: URL) -> (Data, String)? {
        let address = url.absoluteString
        if url.host == "hn.algolia.com" { return hackerNews(url).map { ($0, "application/json") } }
        if address.hasPrefix("https://r.jina.ai/") { return article(address) }
        if url.host == "icons.duckduckgo.com" { return icon(url) }
        if Self.blogFeeds.contains(address) { return (Data(Self.emptyFeed.utf8), "application/atom+xml") }
        if let story = stories.first(where: { $0.pictureURL == address }) {
            return file("images/\(story.id).jpg").map { ($0, "image/jpeg") }
        }
        if let story = stories.first(where: { $0.url == address }) {
            let picture = story.pictureURL.map { "<meta property=\"og:image\" content=\"\($0)\">" } ?? ""
            return (Data("<!doctype html><html><head>\(picture)</head><body></body></html>".utf8), "text/html; charset=utf-8")
        }
        return nil
    }

    private func file(_ name: String) -> Data? {
        try? Data(contentsOf: directory.appendingPathComponent(name))
    }

    /// The one invented article, for every story: the reader also fetches the next story's text, for swiping to it.
    private func article(_ address: String) -> (Data, String)? {
        let page = address.replacingOccurrences(of: "https://r.jina.ai/", with: "")
        guard stories.contains(where: { $0.url == page }),
              let text = file("article.md")
        else { return nil }
        return (Data("Title: demo\n\nMarkdown Content:\n".utf8) + text, "text/plain; charset=utf-8")
    }

    private func hackerNews(_ url: URL) -> Data? {
        let path = url.path.replacingOccurrences(of: "/api/v1/", with: "")
        let body: [String: Any]
        switch path {
        case "search", "search_by_date":
            let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
            let query = items.first { $0.name == "query" }?.value ?? ""
            let words = query.replacingOccurrences(of: "+", with: " ").lowercased().split(separator: " ")
            var hits = stories.filter { story in words.allSatisfy { story.title.lowercased().contains($0) } }
            if path == "search_by_date" { hits.sort { $0.createdAt > $1.createdAt } }
            body = ["page": 0, "nbPages": 1, "hits": hits.map(hit)]
        case "items/\(Self.commentedID)":
            guard let story = stories.first(where: { $0.id == Self.commentedID }) else { return nil }
            body = [
                "id": Int(story.id) ?? 0, "type": "story", "author": story.author, "title": story.title,
                "url": story.url ?? "", "points": story.points, "created_at_i": story.createdAt,
                "children": comments.map(comment),
            ]
        default:
            return nil
        }
        return try? JSONSerialization.data(withJSONObject: body)
    }

    private func hit(_ story: DemoStory) -> [String: Any] {
        var hit: [String: Any] = [
            "objectID": story.id, "title": story.title, "author": story.author, "points": story.points,
            "num_comments": story.comments, "created_at_i": story.createdAt,
        ]
        hit["url"] = story.url
        return hit
    }

    private func comment(_ node: [String: Any]) -> [String: Any] {
        [
            "id": node["id"] ?? 0, "type": "comment", "author": node["author"] ?? "", "text": node["text"] ?? "",
            "created_at_i": now - (node["hoursAgo"] as? Int ?? 0) * Self.secondsPerHour,
            "children": (node["children"] as? [[String: Any]] ?? []).map(comment),
        ]
    }

    /// A rounded square in a colour per site with the site's first letter.
    private func icon(_ url: URL) -> (Data, String)? {
        let site = url.deletingPathExtension().lastPathComponent
        guard stories.contains(where: { $0.url.flatMap { URL(string: $0)?.host } == site }) else { return nil }
        let size = CGSize(width: 64, height: 64)
        let hue = CGFloat(site.unicodeScalars.reduce(0) { ($0 * 31 + Int($1.value)) % 12 }) / 12
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let png = UIGraphicsImageRenderer(size: size, format: format).pngData { _ in
            UIColor(hue: hue, saturation: 0.6, brightness: 0.55, alpha: 1).setFill()
            UIBezierPath(roundedRect: CGRect(origin: .zero, size: size), cornerRadius: 14).fill()
            let letter = String(site.prefix(1)).uppercased() as NSString
            let attributes: [NSAttributedString.Key: Any] = [
                .font: UIFont.boldSystemFont(ofSize: 40), .foregroundColor: UIColor.white,
            ]
            let box = letter.size(withAttributes: attributes)
            letter.draw(at: CGPoint(x: (size.width - box.width) / 2, y: (size.height - box.height) / 2), withAttributes: attributes)
        }
        return (png, "image/png")
    }
}

/// Answers every http(s) request from `DemoWorld.current`.
final class DemoURLProtocol: URLProtocol {
    override class func canInit(with request: URLRequest) -> Bool {
        DemoWorld.current != nil && ["http", "https"].contains(request.url?.scheme ?? "")
    }

    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        guard let url = request.url else { return }
        let answer = DemoWorld.current?.answer(url)
        if answer == nil { NSLog("DemoWorld violation: \(url.absoluteString)") }
        let headers = ["Content-Type": answer?.1 ?? "text/plain"]
        guard let response = HTTPURLResponse(
            url: url, statusCode: answer == nil ? 404 : 200, httpVersion: "HTTP/1.1", headerFields: headers
        ) else { return }
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: answer?.0 ?? Data())
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}
}

extension URLSessionConfiguration {
    /// Ktor makes its sessions from the default configuration, which ignores `URLProtocol.registerClass`.
    fileprivate static func useDemoProtocol() {
        guard let original = class_getClassMethod(self, #selector(getter: URLSessionConfiguration.default)),
              let demo = class_getClassMethod(self, #selector(demoDefault))
        else { fatalError("DemoWorld: no default session configuration") }
        method_exchangeImplementations(original, demo)
    }

    @objc private class func demoDefault() -> URLSessionConfiguration {
        // The implementations are exchanged, so this calls the original getter.
        let configuration = demoDefault()
        configuration.protocolClasses = [DemoURLProtocol.self] + (configuration.protocolClasses ?? [])
        return configuration
    }
}
#endif
