package com.devop.m_feishin.domain.repository

import com.devop.m_feishin.domain.model.*

interface MusicRepository {
    // Albums
    suspend fun getAlbumList(query: AlbumListQuery): BasePaginatedResponse<List<Album>>
    suspend fun getAlbumDetail(id: String): Album
    suspend fun getAlbumInfo(id: String): Pair<String?, String?> // imageUrl, notes

    // Artists
    suspend fun getArtistList(query: ArtistListQuery): BasePaginatedResponse<List<AlbumArtist>>
    suspend fun getAlbumArtistList(query: AlbumArtistListQuery): BasePaginatedResponse<List<AlbumArtist>>
    suspend fun getAlbumArtistDetail(id: String): AlbumArtist
    suspend fun getAlbumArtistTopSongs(id: String, artistName: String, limit: Int = 50): List<Song>

    // Songs
    suspend fun getSongList(query: SongListQuery): BasePaginatedResponse<List<Song>>
    suspend fun getSongDetail(id: String): Song
    suspend fun getRandomSongs(limit: Int = 50, musicFolderId: String? = null): List<Song>
    suspend fun getSimilarSongs(id: String, limit: Int = 50): List<Song>
    suspend fun getTopSongs(artistName: String, limit: Int = 50): List<Song>

    // Genres
    suspend fun getGenreList(query: GenreListQuery): BasePaginatedResponse<List<Genre>>

    // Folders
    suspend fun getFolder(id: String, musicFolderId: String? = null): Folder
    suspend fun getMusicFolders(): List<MusicFolder>

    // Playlists
    suspend fun getPlaylistList(query: PlaylistListQuery): BasePaginatedResponse<List<Playlist>>
    suspend fun getPlaylistDetail(id: String): Playlist
    suspend fun getPlaylistSongs(id: String, startIndex: Int = 0, limit: Int = 500): BasePaginatedResponse<List<Song>>
    suspend fun createPlaylist(name: String, comment: String? = null, public: Boolean? = null): String?
    suspend fun updatePlaylist(id: String, name: String? = null, comment: String? = null, public: Boolean? = null)
    suspend fun deletePlaylist(id: String)
    suspend fun addSongsToPlaylist(playlistId: String, songIds: List<String>)
    suspend fun setPlaylistSongs(playlistId: String, songIds: List<String>)

    // Radio
    suspend fun getRadioStations(): List<RadioStation>
    suspend fun createRadioStation(name: String, streamUrl: String, homepageUrl: String?)
    suspend fun updateRadioStation(id: String, name: String, streamUrl: String, homepageUrl: String?)
    suspend fun deleteRadioStation(id: String)

    // Favorites
    suspend fun createFavorite(ids: List<String>, itemType: LibraryItem)
    suspend fun deleteFavorite(ids: List<String>, itemType: LibraryItem)

    // Search
    suspend fun search(query: SearchQuery): SearchResults

    // Server
    suspend fun getMusicFolderList(): List<MusicFolder>
    suspend fun getServerInfo(): Map<String, String>

    // Streaming
    fun getStreamUrl(song: Song, bitRate: Int? = null, format: String? = null): String
    fun getImageUrl(itemId: String, itemType: LibraryItem, size: Int = 300): String

    // Lyrics
    suspend fun getLyrics(song: Song): Lyrics?

    // Auth
    suspend fun authenticate(url: String, username: String, password: String): AuthenticationResponse
}
