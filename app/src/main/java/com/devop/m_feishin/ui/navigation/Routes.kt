package com.devop.m_feishin.ui.navigation

sealed class Routes(val route: String) {
    // Auth
    object Login : Routes("login")
    object Servers : Routes("servers")
    object AddServer : Routes("servers/add")

    // Main tabs
    object Home : Routes("home")
    object Search : Routes("search")
    object Queue : Routes("queue")
    object Settings : Routes("settings")

    // Library
    object Albums : Routes("library/albums")
    object AlbumDetail : Routes("library/albums/{albumId}") {
        fun build(albumId: String) = "library/albums/$albumId"
    }
    object Artists : Routes("library/artists")
    object ArtistDetail : Routes("library/artists/{artistId}") {
        fun build(artistId: String) = "library/artists/$artistId"
    }
    object AlbumArtists : Routes("library/album-artists")
    object AlbumArtistDetail : Routes("library/album-artists/{artistId}") {
        fun build(artistId: String) = "library/album-artists/$artistId"
    }
    object Songs : Routes("library/songs")
    object Genres : Routes("library/genres")
    object GenreDetail : Routes("library/genres/{genreId}") {
        fun build(genreId: String) = "library/genres/$genreId"
    }
    object Folders : Routes("library/folders")
    object FolderDetail : Routes("library/folders/{folderId}") {
        fun build(folderId: String) = "library/folders/$folderId"
    }
    object Playlists : Routes("playlists")
    object PlaylistDetail : Routes("playlists/{playlistId}") {
        fun build(playlistId: String) = "playlists/$playlistId"
    }
    object Radio : Routes("radio")
    object Favorites : Routes("favorites")
    object Tracks : Routes("tracks")

    // Player
    object NowPlaying : Routes("now-playing")
}
