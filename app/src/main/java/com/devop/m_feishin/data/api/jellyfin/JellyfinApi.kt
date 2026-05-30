package com.devop.m_feishin.data.api.jellyfin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.*

// ─── Jellyfin response types ──────────────────────────────────────────────────

@Serializable
data class JfItemsResponse(
    @SerialName("Items") val items: List<JfItem> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
    @SerialName("StartIndex") val startIndex: Int = 0,
)

@Serializable
data class JfItem(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("SortName") val sortName: String? = null,
    @SerialName("ServerId") val serverId: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("PremiereDate") val premiereDate: String? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("Duration") val duration: Long? = null,
    @SerialName("AlbumArtist") val albumArtist: String? = null,
    @SerialName("AlbumArtists") val albumArtists: List<JfNameId> = emptyList(),
    @SerialName("ArtistItems") val artistItems: List<JfNameId> = emptyList(),
    @SerialName("Album") val album: String? = null,
    @SerialName("AlbumId") val albumId: String? = null,
    @SerialName("AlbumPrimaryImageTag") val albumPrimaryImageTag: String? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("GenreItems") val genreItems: List<JfNameId> = emptyList(),
    @SerialName("UserData") val userData: JfUserData? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String>? = null,
    @SerialName("MediaSources") val mediaSources: List<JfMediaSource>? = null,
    @SerialName("SongCount") val songCount: Int? = null,
    @SerialName("ChildCount") val childCount: Int? = null,
    @SerialName("CumulativeRunTimeTicks") val cumulativeRunTimeTicks: Long? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("Path") val path: String? = null,
    @SerialName("PlaylistItemId") val playlistItemId: String? = null,
    @SerialName("MusicBrainzAlbumId") val musicBrainzAlbumId: String? = null,
    @SerialName("MusicBrainzTrackId") val musicBrainzTrackId: String? = null,
    @SerialName("People") val people: List<JfPerson>? = null,
    @SerialName("Tags") val tags: List<String>? = null,
    @SerialName("ExternalUrls") val externalUrls: List<JfExternalUrl>? = null,
    @SerialName("Taglines") val taglines: List<String>? = null,
    @SerialName("DateCreated") val dateCreated: String? = null,
    @SerialName("LastPlayedDate") val lastPlayedDate: String? = null,
    @SerialName("Studios") val studios: List<JfNameId>? = null,
)

@Serializable
data class JfNameId(
    @SerialName("Name") val name: String = "",
    @SerialName("Id") val id: String = "",
)

@Serializable
data class JfUserData(
    @SerialName("IsFavorite") val isFavorite: Boolean = false,
    @SerialName("PlayCount") val playCount: Int = 0,
    @SerialName("LastPlayedDate") val lastPlayedDate: String? = null,
    @SerialName("UserRating") val userRating: Double? = null,
)

@Serializable
data class JfMediaSource(
    @SerialName("Container") val container: String? = null,
    @SerialName("Path") val path: String? = null,
    @SerialName("Size") val size: Long = 0,
    @SerialName("MediaStreams") val mediaStreams: List<JfMediaStream> = emptyList(),
)

@Serializable
data class JfMediaStream(
    @SerialName("Type") val type: String? = null,
    @SerialName("BitRate") val bitRate: Long? = null,
    @SerialName("BitDepth") val bitDepth: Int? = null,
    @SerialName("Channels") val channels: Int? = null,
    @SerialName("SampleRate") val sampleRate: Int? = null,
)

@Serializable
data class JfPerson(
    @SerialName("Name") val name: String = "",
    @SerialName("Id") val id: String = "",
    @SerialName("Type") val type: String? = null,
    @SerialName("Role") val role: String? = null,
)

@Serializable
data class JfExternalUrl(
    @SerialName("Name") val name: String = "",
    @SerialName("Url") val url: String = "",
)

@Serializable
data class JfAuthResponse(
    @SerialName("User") val user: JfUser? = null,
    @SerialName("AccessToken") val accessToken: String = "",
)

@Serializable
data class JfUser(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Policy") val policy: JfUserPolicy? = null,
)

@Serializable
data class JfUserPolicy(
    @SerialName("IsAdministrator") val isAdministrator: Boolean = false,
)

@Serializable
data class JfPlaylistsResponse(
    @SerialName("Items") val items: List<JfItem> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
)

@Serializable
data class JfCreatePlaylistBody(
    @SerialName("Name") val name: String,
    @SerialName("Ids") val ids: List<String> = emptyList(),
    @SerialName("MediaType") val mediaType: String = "Audio",
)

@Serializable
data class JfCreatePlaylistResponse(@SerialName("Id") val id: String = "")

@Serializable
data class JfUpdatePlaylistBody(
    @SerialName("Name") val name: String? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("Genres") val genres: List<String>? = null,
    @SerialName("Tags") val tags: List<String>? = null,
    @SerialName("IsPublic") val isPublic: Boolean? = null,
)

@Serializable
data class JfLyricsResponse(
    @SerialName("Metadata") val metadata: JfLyricsMetadata? = null,
    @SerialName("Lyrics") val lyrics: List<JfLyricLine> = emptyList(),
)

@Serializable
data class JfLyricsMetadata(
    @SerialName("Artist") val artist: String? = null,
    @SerialName("Album") val album: String? = null,
    @SerialName("Title") val title: String? = null,
    @SerialName("IsSynced") val isSynced: Boolean = false,
)

@Serializable
data class JfLyricLine(
    @SerialName("Start") val start: Long? = null,
    @SerialName("Text") val text: String = "",
)

@Serializable
data class JfGenresResponse(
    @SerialName("Items") val items: List<JfGenreItem> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
)

@Serializable
data class JfGenreItem(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
)

// ─── Retrofit interface ────────────────────────────────────────────────────────

interface JellyfinApi {
    @POST("Users/AuthenticateByName")
    @Headers("Content-Type: application/json")
    suspend fun authenticate(
        @Header("X-Emby-Authorization") authorization: String,
        @Body body: Map<String, String>,
    ): JfAuthResponse

    @GET("Users/{userId}/Items")
    suspend fun getItems(
        @Path("userId") userId: String,
        @Header("X-MediaBrowser-Token") token: String,
        @Query("IncludeItemTypes") includeItemTypes: String? = null,
        @Query("SortBy") sortBy: String? = null,
        @Query("SortOrder") sortOrder: String? = null,
        @Query("Recursive") recursive: Boolean = true,
        @Query("Limit") limit: Int = 50,
        @Query("StartIndex") startIndex: Int = 0,
        @Query("SearchTerm") searchTerm: String? = null,
        @Query("Filters") filters: String? = null,
        @Query("AlbumArtistIds") albumArtistIds: String? = null,
        @Query("ArtistIds") artistIds: String? = null,
        @Query("AlbumIds") albumIds: String? = null,
        @Query("GenreIds") genreIds: String? = null,
        @Query("ParentId") parentId: String? = null,
        @Query("Fields") fields: String = "AudioInfo,Genres,MediaSources,Overview,ParentId,Path,People,ProviderIds,SortName,Tags,Taglines",
        @Query("EnableImageTypes") enableImageTypes: String = "Primary,Backdrop,Banner,Thumb",
        @Query("EnableImages") enableImages: Boolean = true,
    ): JfItemsResponse

    @GET("Users/{userId}/Items/{itemId}")
    suspend fun getItem(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
        @Header("X-MediaBrowser-Token") token: String,
        @Query("Fields") fields: String = "AudioInfo,Genres,MediaSources,Overview,ParentId,Path,People,ProviderIds,SortName,Tags,Taglines",
    ): JfItem

    @GET("MusicGenres")
    suspend fun getGenres(
        @Header("X-MediaBrowser-Token") token: String,
        @Query("UserId") userId: String,
        @Query("SortBy") sortBy: String = "SortName",
        @Query("Recursive") recursive: Boolean = true,
        @Query("Limit") limit: Int = 500,
        @Query("StartIndex") startIndex: Int = 0,
    ): JfGenresResponse

    @GET("Users/{userId}/Views")
    suspend fun getViews(
        @Path("userId") userId: String,
        @Header("X-MediaBrowser-Token") token: String,
    ): JfItemsResponse

    @GET("Library/VirtualFolders")
    suspend fun getVirtualFolders(
        @Header("X-MediaBrowser-Token") token: String,
    ): List<JfItem>

    @GET("Playlists")
    suspend fun getPlaylists(
        @Header("X-MediaBrowser-Token") token: String,
        @Query("UserId") userId: String,
        @Query("Fields") fields: String = "Overview,Genres,SortName",
        @Query("Limit") limit: Int = 500,
    ): JfPlaylistsResponse

    @POST("Playlists")
    @Headers("Content-Type: application/json")
    suspend fun createPlaylist(
        @Header("X-MediaBrowser-Token") token: String,
        @Query("UserId") userId: String,
        @Body body: JfCreatePlaylistBody,
    ): JfCreatePlaylistResponse

    @POST("Playlists/{playlistId}/Items")
    suspend fun addToPlaylist(
        @Header("X-MediaBrowser-Token") token: String,
        @Path("playlistId") playlistId: String,
        @Query("Ids") ids: String,
        @Query("UserId") userId: String,
    )

    @DELETE("Playlists/{playlistId}/Items")
    suspend fun removeFromPlaylist(
        @Header("X-MediaBrowser-Token") token: String,
        @Path("playlistId") playlistId: String,
        @Query("EntryIds") entryIds: String,
    )

    @POST("Items/{itemId}/UserData/{userId}")
    @Headers("Content-Type: application/json")
    suspend fun updateUserData(
        @Header("X-MediaBrowser-Token") token: String,
        @Path("itemId") itemId: String,
        @Path("userId") userId: String,
        @Body body: Map<String, Boolean>,
    )

    @POST("Users/{userId}/FavoriteItems/{itemId}")
    suspend fun markFavorite(
        @Header("X-MediaBrowser-Token") token: String,
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
    )

    @DELETE("Users/{userId}/FavoriteItems/{itemId}")
    suspend fun unmarkFavorite(
        @Header("X-MediaBrowser-Token") token: String,
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
    )

    @GET("Items/{itemId}/Lyrics")
    suspend fun getLyrics(
        @Header("X-MediaBrowser-Token") token: String,
        @Path("itemId") itemId: String,
    ): JfLyricsResponse

    @GET("Items/{itemId}/Similar")
    suspend fun getSimilarItems(
        @Header("X-MediaBrowser-Token") token: String,
        @Path("itemId") itemId: String,
        @Query("UserId") userId: String,
        @Query("Limit") limit: Int = 50,
        @Query("Fields") fields: String = "AudioInfo,Genres,MediaSources,SortName",
    ): JfItemsResponse

    @GET("Artists/{artistId}/Similar")
    suspend fun getSimilarArtists(
        @Header("X-MediaBrowser-Token") token: String,
        @Path("artistId") artistId: String,
        @Query("UserId") userId: String,
        @Query("Limit") limit: Int = 20,
    ): JfItemsResponse
}
