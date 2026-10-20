package com.devop.m_feishin.domain.model

import kotlinx.serialization.Serializable

// ─── Enums ────────────────────────────────────────────────────────────────────

enum class ServerType { JELLYFIN, NAVIDROME, SUBSONIC }

enum class LibraryItem {
    ALBUM, ALBUM_ARTIST, ARTIST, FOLDER, GENRE,
    PLAYLIST, PLAYLIST_SONG, QUEUE_SONG, RADIO_STATION, SONG
}

enum class SortOrder { ASC, DESC }
enum class ExplicitStatus { CLEAN, EXPLICIT }
enum class ImageType { BACKDROP, LOGO, PRIMARY, SCREENSHOT }

enum class PlayerStatus { PLAYING, PAUSED, STOPPED }
enum class ShuffleMode { NONE, TRACK }
enum class RepeatMode { NONE, ONE, ALL }

enum class AlbumListSort {
    ALBUM_ARTIST, ARTIST, COMMUNITY_RATING, CRITIC_RATING, DURATION,
    EXPLICIT_STATUS, FAVORITED, ID, NAME, PLAY_COUNT, RANDOM, RATING,
    RECENTLY_ADDED, RECENTLY_PLAYED, RELEASE_DATE, SONG_COUNT, SORT_NAME, YEAR
}

enum class SongListSort {
    ALBUM, ALBUM_ARTIST, ARTIST, BPM, CHANNELS, COMMENT, DURATION,
    EXPLICIT_STATUS, FAVORITED, GENRE, ID, NAME, PLAY_COUNT, RANDOM,
    RATING, RECENTLY_ADDED, RECENTLY_PLAYED, RELEASE_DATE, SORT_NAME, YEAR
}

enum class ArtistListSort {
    ALBUM, ALBUM_COUNT, DURATION, FAVORITED, NAME, PLAY_COUNT,
    RANDOM, RATING, RECENTLY_ADDED, RELEASE_DATE, SONG_COUNT
}

enum class AlbumArtistListSort {
    ALBUM, ALBUM_COUNT, DURATION, FAVORITED, NAME, PLAY_COUNT,
    RANDOM, RATING, RECENTLY_ADDED, RELEASE_DATE, SONG_COUNT
}

enum class PlaylistListSort { DURATION, NAME, OWNER, PUBLIC, SONG_COUNT, UPDATED_AT }
enum class GenreListSort { NAME }

// ─── Shared sub-types ─────────────────────────────────────────────────────────

@Serializable
data class RelatedArtist(
    val id: String,
    val imageId: String?,
    val imageUrl: String?,
    val name: String,
    val userFavorite: Boolean,
    val userRating: Int?,
)

@Serializable
data class Genre(
    val id: String,
    val name: String,
    val albumCount: Int?,
    val songCount: Int?,
    val imageUrl: String?,
    val imageId: String?,
    val serverId: String,
    val serverType: ServerType,
)

@Serializable
data class GainInfo(val album: Float?, val track: Float?)

@Serializable
data class MusicFolder(val id: String, val name: String)

// ─── Core domain types ────────────────────────────────────────────────────────

@Serializable
data class Song(
    val id: String,
    val name: String,
    val sortName: String,
    val album: String?,
    val albumId: String,
    val albumArtistName: String,
    val albumArtists: List<RelatedArtist>,
    val artistName: String,
    val artists: List<RelatedArtist>,
    val bitDepth: Int?,
    val bitRate: Int,
    val bpm: Int?,
    val channels: Int?,
    val comment: String?,
    val compilation: Boolean?,
    val container: String?,
    val createdAt: String,
    val discNumber: Int,
    val discSubtitle: String?,
    val duration: Int,
    val explicitStatus: ExplicitStatus?,
    val gain: GainInfo?,
    val genres: List<Genre>,
    val moods: List<String>,
    val imageId: String?,
    val imageUrl: String?,
    val lastPlayedAt: String?,
    val lyrics: String?,
    val mbzRecordingId: String?,
    val path: String?,
    val playCount: Int,
    val releaseDate: String?,
    val releaseYear: Int?,
    val sampleRate: Int?,
    val size: Long,
    val trackNumber: Int,
    val updatedAt: String,
    val userFavorite: Boolean,
    val userRating: Int?,
    val serverId: String,
    val serverType: ServerType,
)

@Serializable
data class QueueSong(
    val song: Song,
    val uniqueId: String,
)

@Serializable
data class Album(
    val id: String,
    val name: String,
    val sortName: String,
    val albumArtistName: String,
    val albumArtists: List<RelatedArtist>,
    val artists: List<RelatedArtist>,
    val comment: String?,
    val createdAt: String,
    val duration: Int?,
    val explicitStatus: ExplicitStatus?,
    val genres: List<Genre>,
    val imageId: String?,
    val imageUrl: String?,
    val isCompilation: Boolean?,
    val lastPlayedAt: String?,
    val mbzId: String?,
    val originalYear: Int?,
    val playCount: Int?,
    val releaseDate: String?,
    val releaseType: String?,
    val releaseYear: Int?,
    val size: Long?,
    val songCount: Int?,
    val songs: List<Song>?,
    val updatedAt: String,
    val userFavorite: Boolean,
    val userRating: Int?,
    val version: String?,
    val serverId: String,
    val serverType: ServerType,
)

@Serializable
data class AlbumArtist(
    val id: String,
    val name: String,
    val albumCount: Int?,
    val biography: String?,
    val duration: Int?,
    val genres: List<Genre>,
    val imageId: String?,
    val imageUrl: String?,
    val lastPlayedAt: String?,
    val mbz: String?,
    val playCount: Int?,
    val similarArtists: List<RelatedArtist>?,
    val songCount: Int?,
    val userFavorite: Boolean,
    val userRating: Int?,
    val serverId: String,
    val serverType: ServerType,
    val isArtist: Boolean = false,
)

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val description: String?,
    val duration: Int?,
    val genres: List<Genre>,
    val imageId: String?,
    val imageUrl: String?,
    val owner: String?,
    val ownerId: String?,
    val public: Boolean?,
    val isSmart: Boolean,
    val rulesJson: String?,
    val size: Long?,
    val songCount: Int?,
    val serverId: String,
    val serverType: ServerType,
)

@Serializable
data class RadioStation(
    val id: String,
    val name: String,
    val streamUrl: String,
    val homePageUrl: String?,
    val imageUrl: String?,
    val serverId: String,
    val serverType: ServerType,
)

@Serializable
data class Folder(
    val id: String,
    val name: String,
    val parentId: String?,
    val imageId: String?,
    val imageUrl: String?,
    val subfolders: List<Folder>?,
    val songs: List<Song>?,
    val serverId: String,
    val serverType: ServerType,
)

@Serializable
data class User(
    val id: String,
    val name: String,
    val email: String?,
    val isAdmin: Boolean?,
    val createdAt: String?,
    val lastLoginAt: String?,
    val updatedAt: String?,
)

// ─── Player state ─────────────────────────────────────────────────────────────

@Serializable
data class QueueData(
    val defaultOrder: List<String>,
    val shuffledOrder: List<Int>,
    val songs: Map<String, QueueSong>,
)

data class PlayerData(
    val currentSong: QueueSong?,
    val nextSong: QueueSong?,
    val previousSong: QueueSong?,
    val index: Int,
    val queueLength: Int,
    val status: PlayerStatus,
    val shuffleMode: ShuffleMode,
    val repeatMode: RepeatMode,
    val volume: Float,
    val muted: Boolean,
    val speed: Float,
)

// ─── Server ───────────────────────────────────────────────────────────────────

@Serializable
data class ServerListItem(
    val id: String,
    val name: String,
    val url: String,
    val username: String,
    val type: ServerType,
    val userId: String?,
    val isAdmin: Boolean?,
    val musicFolderId: List<String>?,
    val preferRemoteUrl: Boolean?,
    val remoteUrl: String?,
    val savePassword: Boolean?,
    val version: String?,
)

@Serializable
data class ServerListItemWithCredential(
    val server: ServerListItem,
    val credential: String,
    val ndCredential: String?,
)

data class AuthenticationResponse(
    val credential: String,
    val isAdmin: Boolean?,
    val ndCredential: String?,
    val userId: String?,
    val username: String,
)

// ─── API query / response wrappers ────────────────────────────────────────────

data class BasePaginatedResponse<T>(
    val items: T,
    val startIndex: Int,
    val totalRecordCount: Int?,
)

data class AlbumListQuery(
    val sortBy: AlbumListSort = AlbumListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val limit: Int = 50,
    val startIndex: Int = 0,
    val searchTerm: String? = null,
    val favorite: Boolean? = null,
    val artistIds: List<String>? = null,
    val genreIds: List<String>? = null,
    val musicFolderId: String? = null,
    val minYear: Int? = null,
    val maxYear: Int? = null,
)

data class SongListQuery(
    val sortBy: SongListSort = SongListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val limit: Int = 50,
    val startIndex: Int = 0,
    val searchTerm: String? = null,
    val favorite: Boolean? = null,
    val albumIds: List<String>? = null,
    val artistIds: List<String>? = null,
    val albumArtistIds: List<String>? = null,
    val genreIds: List<String>? = null,
    val musicFolderId: String? = null,
)

data class ArtistListQuery(
    val sortBy: ArtistListSort = ArtistListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val limit: Int = 50,
    val startIndex: Int = 0,
    val searchTerm: String? = null,
    val favorite: Boolean? = null,
    val musicFolderId: String? = null,
)

data class AlbumArtistListQuery(
    val sortBy: AlbumArtistListSort = AlbumArtistListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val limit: Int = 50,
    val startIndex: Int = 0,
    val searchTerm: String? = null,
    val favorite: Boolean? = null,
    val musicFolderId: String? = null,
)

data class PlaylistListQuery(
    val sortBy: PlaylistListSort = PlaylistListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val limit: Int = 50,
    val startIndex: Int = 0,
    val searchTerm: String? = null,
)

data class GenreListQuery(
    val sortBy: GenreListSort = GenreListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val limit: Int = 200,
    val startIndex: Int = 0,
    val searchTerm: String? = null,
    val musicFolderId: String? = null,
)

data class SearchQuery(
    val searchTerm: String,
    val albumLimit: Int = 200,
    val artistLimit: Int = 200,
    val songLimit: Int = 200,
    val musicFolderId: String? = null,
)

data class SearchResults(
    val albums: List<Album>,
    val artists: List<AlbumArtist>,
    val songs: List<Song>,
)

data class LyricLine(val timestamp: Long?, val text: String)

data class Lyrics(
    val plain: String?,
    val synced: List<LyricLine>?,
)
