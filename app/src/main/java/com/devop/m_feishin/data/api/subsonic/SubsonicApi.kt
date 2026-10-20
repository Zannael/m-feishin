package com.devop.m_feishin.data.api.subsonic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Query

// ─── Response wrapper ─────────────────────────────────────────────────────────

@Serializable
data class SubsonicResponse<T>(
    @SerialName("subsonic-response") val response: T,
)

@Serializable
data class SubsonicBaseResponse(
    val status: String,
    val version: String,
    val error: SubsonicError? = null,
)

@Serializable
data class SubsonicError(val code: Int, val message: String)

// ─── Sub-response wrappers ────────────────────────────────────────────────────

@Serializable
data class SsAlbumListResponse(
    val status: String,
    val version: String,
    val albumList2: SsAlbumList? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsAlbumDetailResponse(
    val status: String,
    val version: String,
    val album: SsAlbum? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsArtistsResponse(
    val status: String,
    val version: String,
    val artists: SsArtistIndex? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsArtistResponse(
    val status: String,
    val version: String,
    val artist: SsArtist? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsArtistInfoResponse(
    val status: String,
    val version: String,
    val artistInfo2: SsArtistInfo? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsGenresResponse(
    val status: String,
    val version: String,
    val genres: SsGenres? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsPlaylistsResponse(
    val status: String,
    val version: String,
    val playlists: SsPlaylists? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsPlaylistResponse(
    val status: String,
    val version: String,
    val playlist: SsPlaylist? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsRadioResponse(
    val status: String,
    val version: String,
    val internetRadioStations: SsInternetRadioStations? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsRandomSongsResponse(
    val status: String,
    val version: String,
    val randomSongs: SsSongList? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsSimilarSongsResponse(
    val status: String,
    val version: String,
    val similarSongs2: SsSongList? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsTopSongsResponse(
    val status: String,
    val version: String,
    val topSongs: SsSongList? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsSearchResponse(
    val status: String,
    val version: String,
    val searchResult3: SsSearchResult? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsStarred2Response(
    val status: String,
    val version: String,
    val starred2: SsStarred2? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsStarred2(
    val artist: List<SsArtistEntry> = emptyList(),
    val album: List<SsAlbumEntry> = emptyList(),
    val song: List<SsSong> = emptyList(),
)

@Serializable
data class SsMusicFoldersResponse(
    val status: String,
    val version: String,
    val musicFolders: SsMusicFolders? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsDirectoriesResponse(
    val status: String,
    val version: String,
    val directory: SsDirectory? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsLyricsResponse(
    val status: String,
    val version: String,
    val lyrics: SsLyrics? = null,
    val lyricsList: SsLyricsList? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsPingResponse(
    val status: String,
    val version: String,
    val type: String? = null,
    val serverVersion: String? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsUserResponse(
    val status: String,
    val version: String,
    val user: SsUser? = null,
    val error: SubsonicError? = null,
)

@Serializable
data class SsSongResponse(
    val status: String,
    val version: String,
    val song: SsSong? = null,
    val error: SubsonicError? = null,
)

// ─── Domain objects ────────────────────────────────────────────────────────────

@Serializable
data class SsAlbumList(val album: List<SsAlbumEntry> = emptyList())

@Serializable
data class SsAlbumEntry(
    val id: String,
    val name: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int? = null,
    val duration: Int? = null,
    val playCount: Long? = null,
    val created: String? = null,
    val starred: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    val genres: List<SsGenreEntry>? = null,
    val artists: List<SsArtistEntry>? = null,
    val isCompilation: Boolean? = null,
    val sortName: String? = null,
    val userRating: Int? = null,
    val originalReleaseDate: SsPartialDate? = null,
    val releaseDate: SsPartialDate? = null,
    val releaseTypes: List<String>? = null,
    val moods: List<String>? = null,
    val recordLabels: List<SsRecordLabel>? = null,
    val musicBrainzId: String? = null,
    val discTitles: List<SsDiscTitle>? = null,
    val contributors: List<SsContributor>? = null,
    val explicitStatus: String? = null,
)

@Serializable
data class SsAlbum(
    val id: String,
    val name: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int? = null,
    val duration: Int? = null,
    val playCount: Long? = null,
    val created: String? = null,
    val starred: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    val genres: List<SsGenreEntry>? = null,
    val artists: List<SsArtistEntry>? = null,
    val song: List<SsSong> = emptyList(),
    val isCompilation: Boolean? = null,
    val sortName: String? = null,
    val userRating: Int? = null,
    val originalReleaseDate: SsPartialDate? = null,
    val releaseDate: SsPartialDate? = null,
    val releaseTypes: List<String>? = null,
    val musicBrainzId: String? = null,
    val contributors: List<SsContributor>? = null,
    val explicitStatus: String? = null,
    val recordLabels: List<SsRecordLabel>? = null,
)

@Serializable
data class SsSong(
    val id: String,
    val title: String? = null,
    val parent: String? = null,
    val isDir: Boolean? = null,
    val album: String? = null,
    val albumId: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val track: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val genres: List<SsGenreEntry>? = null,
    val moods: List<String>? = null,
    val artists: List<SsArtistEntry>? = null,
    val albumArtists: List<SsArtistEntry>? = null,
    val coverArt: String? = null,
    val size: Long? = null,
    val contentType: String? = null,
    val suffix: String? = null,
    val duration: Int? = null,
    val bitRate: Int? = null,
    val path: String? = null,
    val playCount: Long? = null,
    val discNumber: Int? = null,
    val created: String? = null,
    val starred: String? = null,
    val albumArtist: String? = null,
    val type: String? = null,
    val userRating: Int? = null,
    val bpm: Int? = null,
    val comment: String? = null,
    val sortName: String? = null,
    val musicBrainzId: String? = null,
    val samplingRate: Int? = null,
    val channelCount: Int? = null,
    val bitDepth: Int? = null,
    val mediaType: String? = null,
    val isVideo: Boolean? = null,
    val replayGain: SsReplayGain? = null,
    val contributors: List<SsContributor>? = null,
    val explicitStatus: String? = null,
    val lastPlayed: String? = null,
    val lyrics: List<SsStructuredLyrics>? = null,
)

@Serializable
data class SsSongList(val song: List<SsSong> = emptyList())

@Serializable
data class SsArtistIndex(val index: List<SsIndex> = emptyList())

@Serializable
data class SsIndex(val name: String, val artist: List<SsArtistEntry> = emptyList())

@Serializable
data class SsArtistEntry(val id: String, val name: String, val coverArt: String? = null)

@Serializable
data class SsArtist(
    val id: String,
    val name: String,
    val coverArt: String? = null,
    val albumCount: Int? = null,
    val starred: String? = null,
    val musicBrainzId: String? = null,
    val sortName: String? = null,
    val biography: String? = null,
    val userRating: Int? = null,
    val album: List<SsAlbumEntry> = emptyList(),
)

@Serializable
data class SsArtistInfo(
    val biography: String? = null,
    val musicBrainzId: String? = null,
    val lastFmUrl: String? = null,
    val smallImageUrl: String? = null,
    val mediumImageUrl: String? = null,
    val largeImageUrl: String? = null,
    val similarArtist: List<SsArtistEntry> = emptyList(),
)

@Serializable
data class SsGenres(val genre: List<SsGenreDetail> = emptyList())

@Serializable
data class SsGenreDetail(
    val value: String? = null,
    val songCount: Int? = null,
    val albumCount: Int? = null,
)

@Serializable
data class SsGenreEntry(val name: String)

@Serializable
data class SsPlaylists(val playlist: List<SsPlaylistEntry> = emptyList())

@Serializable
data class SsPlaylistEntry(
    val id: String,
    val name: String,
    val comment: String? = null,
    val owner: String? = null,
    val public: Boolean? = null,
    val songCount: Int? = null,
    val duration: Int? = null,
    val created: String? = null,
    val changed: String? = null,
    val coverArt: String? = null,
    val allowedUser: List<String>? = null,
    val rules: JsonElement? = null,
    val sync: Boolean? = null,
    val uploadedImage: String? = null,
)

@Serializable
data class SsPlaylist(
    val id: String,
    val name: String,
    val comment: String? = null,
    val owner: String? = null,
    val public: Boolean? = null,
    val songCount: Int? = null,
    val duration: Int? = null,
    val created: String? = null,
    val changed: String? = null,
    val coverArt: String? = null,
    val rules: JsonElement? = null,
    val sync: Boolean? = null,
    val uploadedImage: String? = null,
    val entry: List<SsSong> = emptyList(),
)

@Serializable
data class SsInternetRadioStations(val internetRadioStation: List<SsRadioStation> = emptyList())

@Serializable
data class SsRadioStation(
    val id: String,
    val name: String,
    val streamUrl: String,
    val homePageUrl: String? = null,
)

@Serializable
data class SsSearchResult(
    val artist: List<SsArtistEntry> = emptyList(),
    val album: List<SsAlbumEntry> = emptyList(),
    val song: List<SsSong> = emptyList(),
)

@Serializable
data class SsMusicFolders(val musicFolder: List<SsMusicFolder> = emptyList())

@Serializable
data class SsMusicFolder(val id: String, val name: String? = null)

@Serializable
data class SsDirectory(
    val id: String,
    val parent: String? = null,
    val name: String? = null,
    val starred: String? = null,
    val child: List<SsDirectoryChild> = emptyList(),
)

@Serializable
data class SsDirectoryChild(
    val id: String,
    val parent: String? = null,
    val isDir: Boolean = false,
    val title: String? = null,
    val album: String? = null,
    val artist: String? = null,
    val track: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val coverArt: String? = null,
    val size: Long? = null,
    val contentType: String? = null,
    val suffix: String? = null,
    val duration: Int? = null,
    val bitRate: Int? = null,
    val path: String? = null,
)

@Serializable
data class SsLyrics(
    val artist: String? = null,
    val title: String? = null,
    val value: String? = null,
)

@Serializable
data class SsLyricsList(val structuredLyrics: List<SsStructuredLyrics> = emptyList())

@Serializable
data class SsStructuredLyrics(
    val displayArtist: String? = null,
    val displayTitle: String? = null,
    val lang: String? = null,
    val offset: Long? = null,
    val synced: Boolean = false,
    val line: List<SsLyricLine> = emptyList(),
)

@Serializable
data class SsLyricLine(val start: Long? = null, val value: String)

@Serializable
data class SsUser(
    val username: String,
    val email: String? = null,
    val adminRole: Boolean? = null,
    val downloadRole: Boolean? = null,
    val uploadRole: Boolean? = null,
    val playlistRole: Boolean? = null,
    val commentRole: Boolean? = null,
    val coverArtRole: Boolean? = null,
    val podcastRole: Boolean? = null,
    val streamRole: Boolean? = null,
    val jukeboxRole: Boolean? = null,
    val shareRole: Boolean? = null,
    val videoConversionRole: Boolean? = null,
)

@Serializable
data class SsPartialDate(val year: Int? = null, val month: Int? = null, val day: Int? = null)

@Serializable
data class SsReplayGain(
    val trackGain: Float? = null,
    val albumGain: Float? = null,
    val trackPeak: Float? = null,
    val albumPeak: Float? = null,
    val baseGain: Float? = null,
    val fallbackGain: Float? = null,
)

@Serializable
data class SsContributor(
    val role: String,
    val subRole: String? = null,
    val artist: SsArtistEntry,
)

@Serializable
data class SsRecordLabel(val name: String)

@Serializable
data class SsDiscTitle(val disc: Int, val title: String)

// ─── Retrofit interface ────────────────────────────────────────────────────────

interface SubsonicApi {
    @GET("rest/ping.view")
    suspend fun ping(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPingResponse>

    @GET("rest/getAlbumList2.view")
    suspend fun getAlbumList2(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("type") type: String,
        @Query("size") size: Int = 50,
        @Query("offset") offset: Int = 0,
        @Query("fromYear") fromYear: Int? = null,
        @Query("toYear") toYear: Int? = null,
        @Query("genre") genre: String? = null,
        @Query("musicFolderId") musicFolderId: String? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsAlbumListResponse>

    @GET("rest/getAlbum.view")
    suspend fun getAlbum(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsAlbumDetailResponse>

    @GET("rest/getArtists.view")
    suspend fun getArtists(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("musicFolderId") musicFolderId: String? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsArtistsResponse>

    @GET("rest/getArtist.view")
    suspend fun getArtist(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsArtistResponse>

    @GET("rest/getArtistInfo2.view")
    suspend fun getArtistInfo2(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("count") count: Int = 20,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsArtistInfoResponse>

    @GET("rest/getGenres.view")
    suspend fun getGenres(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsGenresResponse>

    @GET("rest/getPlaylists.view")
    suspend fun getPlaylists(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPlaylistsResponse>

    @GET("rest/getPlaylist.view")
    suspend fun getPlaylist(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPlaylistResponse>

    @GET("rest/createPlaylist.view")
    suspend fun createPlaylist(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("name") name: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPlaylistResponse>

    @GET("rest/updatePlaylist.view")
    suspend fun updatePlaylist(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("playlistId") playlistId: String,
        @Query("name") name: String? = null,
        @Query("comment") comment: String? = null,
        @Query("public") public: Boolean? = null,
        @Query("songIdToAdd") songIdToAdd: List<String>? = null,
        @Query("songIndexToRemove") songIndexToRemove: List<Int>? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPingResponse>

    @GET("rest/deletePlaylist.view")
    suspend fun deletePlaylist(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPingResponse>

    @GET("rest/star.view")
    suspend fun star(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: List<String>? = null,
        @Query("albumId") albumId: List<String>? = null,
        @Query("artistId") artistId: List<String>? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPingResponse>

    @GET("rest/unstar.view")
    suspend fun unstar(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: List<String>? = null,
        @Query("albumId") albumId: List<String>? = null,
        @Query("artistId") artistId: List<String>? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPingResponse>

    @GET("rest/getInternetRadioStations.view")
    suspend fun getInternetRadioStations(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsRadioResponse>

    @GET("rest/createInternetRadioStation.view")
    suspend fun createInternetRadioStation(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("streamUrl") streamUrl: String,
        @Query("name") name: String,
        @Query("homepageUrl") homepageUrl: String? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPingResponse>

    @GET("rest/updateInternetRadioStation.view")
    suspend fun updateInternetRadioStation(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("streamUrl") streamUrl: String,
        @Query("name") name: String,
        @Query("homepageUrl") homepageUrl: String? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPingResponse>

    @GET("rest/deleteInternetRadioStation.view")
    suspend fun deleteInternetRadioStation(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsPingResponse>

    @GET("rest/getRandomSongs.view")
    suspend fun getRandomSongs(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("size") size: Int = 50,
        @Query("genre") genre: String? = null,
        @Query("fromYear") fromYear: Int? = null,
        @Query("toYear") toYear: Int? = null,
        @Query("musicFolderId") musicFolderId: String? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsRandomSongsResponse>

    @GET("rest/getSimilarSongs2.view")
    suspend fun getSimilarSongs2(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("count") count: Int = 50,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsSimilarSongsResponse>

    @GET("rest/getTopSongs.view")
    suspend fun getTopSongs(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("artist") artist: String,
        @Query("count") count: Int = 50,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsTopSongsResponse>

    @GET("rest/getStarred2.view")
    suspend fun getStarred2(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("musicFolderId") musicFolderId: String? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsStarred2Response>

    @GET("rest/search3.view")
    suspend fun search3(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("query") query: String,
        @Query("artistCount") artistCount: Int = 25,
        @Query("artistOffset") artistOffset: Int = 0,
        @Query("albumCount") albumCount: Int = 25,
        @Query("albumOffset") albumOffset: Int = 0,
        @Query("songCount") songCount: Int = 25,
        @Query("songOffset") songOffset: Int = 0,
        @Query("musicFolderId") musicFolderId: String? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsSearchResponse>

    @GET("rest/getMusicFolders.view")
    suspend fun getMusicFolders(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsMusicFoldersResponse>

    @GET("rest/getMusicDirectory.view")
    suspend fun getMusicDirectory(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsDirectoriesResponse>

    @GET("rest/getLyrics.view")
    suspend fun getLyrics(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("artist") artist: String? = null,
        @Query("title") title: String? = null,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsLyricsResponse>

    @GET("rest/getLyricsBySongId.view")
    suspend fun getLyricsBySongId(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsLyricsResponse>

    @GET("rest/getUser.view")
    suspend fun getUser(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("username") targetUsername: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsUserResponse>

    @GET("rest/getSong.view")
    suspend fun getSong(
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("id") id: String,
        @Query("v") version: String = "1.15.0",
        @Query("c") client: String = "m-feishin",
        @Query("f") format: String = "json",
    ): SubsonicResponse<SsSongResponse>
}
