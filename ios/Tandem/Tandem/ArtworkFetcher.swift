import Foundation
import MediaPlayer
import UIKit

/// Resolves album art for the track the watch reports over the Tandem channel.
/// Primary source: the system music player's now-playing item (real artwork for
/// Apple Music / iTunes library playback). Fallback: iTunes Search API artwork
/// matched by "artist title", which covers Spotify, YouTube Music, etc.
enum ArtworkFetcher {

    struct Result: Decodable {
        let artworkUrl100: String?
    }
    private struct SearchResponse: Decodable { let results: [Result] }

    static func fetch(title: String, artist: String) async -> Data? {
        if let local = systemPlayerArtwork(matching: title) { return local }
        return await iTunesArtwork(title: title, artist: artist)
    }

    /// Artwork straight from the Music app's playback queue. Media library
    /// access may be unauthorized — request once, fail soft to the API path.
    private static func systemPlayerArtwork(matching title: String) -> Data? {
        guard MPMediaLibrary.authorizationStatus() == .authorized else { return nil }
        let player = MPMusicPlayerController.systemMusicPlayer
        guard let item = player.nowPlayingItem,
              let artwork = item.artwork,
              let image = artwork.image(at: CGSize(width: 450, height: 450))
        else { return nil }
        // Trust the system item only when it is plausibly the same track the
        // watch reported; AMS title vs. library title can differ in casing.
        if let itemTitle = item.title, !title.isEmpty,
           !itemTitle.localizedCaseInsensitiveContains(title),
           !title.localizedCaseInsensitiveContains(itemTitle) {
            return nil
        }
        return image.jpegData(compressionQuality: 0.72)
    }

    static func requestAuthorization() async {
        if MPMediaLibrary.authorizationStatus() == .notDetermined {
            _ = await MPMediaLibrary.requestAuthorization()
        }
    }

    private static func iTunesArtwork(title: String, artist: String) async -> Data? {
        let term = "\(artist) \(title)"
        guard let q = term.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed),
              let url = URL(string: "https://itunes.apple.com/search?term=\(q)&entity=song&media=music&limit=1")
        else { return nil }

        guard let (data, _) = try? await URLSession.shared.data(from: url),
              let resp = try? JSONDecoder().decode(SearchResponse.self, from: data),
              let small = resp.results.first?.artworkUrl100
        else { return nil }

        // iTunes serves size-templated URLs; ask for 300px for a 450px watch screen.
        let big = small.replacingOccurrences(of: "100x100", with: "300x300")
        guard let artURL = URL(string: big),
              let (img, _) = try? await URLSession.shared.data(from: artURL),
              let ui = UIImage(data: img)
        else { return nil }
        return ui.jpegData(compressionQuality: 0.72)
    }
}
