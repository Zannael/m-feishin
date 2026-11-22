package com.devop.m_feishin.data.api.subsonic

import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.domain.repository.MusicRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest

open class SubsonicRepository(
    private val api: SubsonicApi,
    private val serverUrl: String,
    private val username: String,
    private val credential: String,
    private val serverId: String,
) : MusicRepository {

    // ─── Auth helpers ─────────────────────────────────────────────────────────

    private fun salt() = (1..12)
        .map { "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".random() }
        .joinToString("")

    private fun token(password: String, salt: String): String {
        val md5 = MessageDigest.getInstance("MD5")
        return md5.digest("$password$salt".toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    private fun authParams(): Triple<String, String, String> {
        val s = salt()
        val t = token(credential, s)
        return Triple(username, t, s)
    }

    // ─── Auth ────────────────────────────────────────────────────────────────

    override suspend fun authenticate(url: String, username: String, password: String): AuthenticationResponse {
        val s = salt()
        val t = token(password, s)
        val response = api.getUser(username, t, s, username).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "Auth failed")
        return AuthenticationResponse(
            credential = password,
            isAdmin = response.user?.adminRole,
            ndCredential = null,
            userId = null,
            username = username,
        )
    }

    // ─── Albums ──────────────────────────────────────────────────────────────

    override suspend fun getAlbumList(query: AlbumListQuery): BasePaginatedResponse<List<Album>> {
        val (u, t, s) = authParams()
        if (query.favorite == true) {
            val response = api.getStarred2(u, t, s, musicFolderId = query.musicFolderId).response
            if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
            val all = response.starred2?.album?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
            val sorted = if (query.sortOrder == SortOrder.DESC) all.sortedByDescending { (it.sortName.ifBlank { it.name }).lowercase() }
            else all.sortedBy { (it.sortName.ifBlank { it.name }).lowercase() }
            val page = sorted.drop(query.startIndex).take(query.limit)
            return BasePaginatedResponse(page, query.startIndex, sorted.size)
        }
        // An artist's discography comes from getArtist (getAlbumList2 has no artist filter).
        val artistId = query.artistIds?.firstOrNull()
        if (!artistId.isNullOrBlank()) {
            val artistResponse = api.getArtist(u, t, s, artistId).response
            if (artistResponse.status != "ok") throw Exception(artistResponse.error?.message ?: "API error")
            val all = artistResponse.artist?.album?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
            val sorted = when (query.sortBy) {
                AlbumListSort.YEAR, AlbumListSort.RELEASE_DATE ->
                    if (query.sortOrder == SortOrder.DESC) all.sortedByDescending { it.releaseYear ?: 0 }
                    else all.sortedBy { it.releaseYear ?: 0 }
                else ->
                    if (query.sortOrder == SortOrder.DESC) all.sortedByDescending { (it.sortName.ifBlank { it.name }).lowercase() }
                    else all.sortedBy { (it.sortName.ifBlank { it.name }).lowercase() }
            }
            val page = sorted.drop(query.startIndex).take(query.limit)
            return BasePaginatedResponse(page, query.startIndex, sorted.size)
        }

        val type = when (query.sortBy) {
            AlbumListSort.RECENTLY_ADDED -> "newest"
            AlbumListSort.RECENTLY_PLAYED -> "recent"
            AlbumListSort.PLAY_COUNT -> "frequent"
            AlbumListSort.RANDOM -> "random"
            AlbumListSort.FAVORITED -> "starred"
            AlbumListSort.YEAR, AlbumListSort.RELEASE_DATE -> "byYear"
            AlbumListSort.ALBUM_ARTIST -> "alphabeticalByArtist"
            else -> "alphabeticalByName"
        }
        // type=byYear requires fromYear/toYear; order is implied by their direction.
        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val fromYear: Int?
        val toYear: Int?
        if (type == "byYear") {
            if (query.sortOrder == SortOrder.DESC) { fromYear = currentYear; toYear = 0 }
            else { fromYear = 0; toYear = currentYear }
        } else { fromYear = null; toYear = null }
        val response = api.getAlbumList2(
            username = u, token = t, salt = s,
            type = type, size = query.limit, offset = query.startIndex,
            fromYear = fromYear, toYear = toYear,
            musicFolderId = query.musicFolderId,
        ).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val albums = response.albumList2?.album?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
        return BasePaginatedResponse(albums, query.startIndex, null)
    }

    override suspend fun getAlbumDetail(id: String): Album {
        val (u, t, s) = authParams()
        val response = api.getAlbum(u, t, s, id).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.album?.toDomain(serverId, ::coverUrl) ?: throw Exception("Album not found")
    }

    override suspend fun getAlbumInfo(id: String): Pair<String?, String?> = Pair(null, null)

    // ─── Artists ─────────────────────────────────────────────────────────────

    override suspend fun getArtistList(query: ArtistListQuery): BasePaginatedResponse<List<AlbumArtist>> {
        val (u, t, s) = authParams()
        val response = api.getArtists(u, t, s, musicFolderId = query.musicFolderId).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val all = response.artists?.index?.flatMap { idx ->
            idx.artist.map { it.toAlbumArtist(serverId, ::coverUrl) }
        } ?: emptyList()
        val sorted = if (query.sortOrder == SortOrder.DESC) all.sortedByDescending { it.name }
        else all.sortedBy { it.name }
        val filtered = if (query.searchTerm != null)
            sorted.filter { it.name.contains(query.searchTerm, ignoreCase = true) }
        else sorted
        val page = filtered.drop(query.startIndex).take(query.limit)
        return BasePaginatedResponse(page, query.startIndex, filtered.size)
    }

    override suspend fun getAlbumArtistList(query: AlbumArtistListQuery): BasePaginatedResponse<List<AlbumArtist>> {
        val (u, t, s) = authParams()
        val response = api.getArtists(u, t, s, musicFolderId = query.musicFolderId).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val all = response.artists?.index?.flatMap { idx ->
            idx.artist.map { it.toAlbumArtist(serverId, ::coverUrl) }
        } ?: emptyList()
        val sorted = if (query.sortOrder == SortOrder.DESC) all.sortedByDescending { it.name }
        else all.sortedBy { it.name }
        val filtered = if (query.searchTerm != null)
            sorted.filter { it.name.contains(query.searchTerm, ignoreCase = true) }
        else sorted
        val page = filtered.drop(query.startIndex).take(query.limit)
        return BasePaginatedResponse(page, query.startIndex, filtered.size)
    }

    override suspend fun getAlbumArtistDetail(id: String): AlbumArtist {
        val (u, t, s) = authParams()
        val artistResponse = api.getArtist(u, t, s, id).response
        if (artistResponse.status != "ok") throw Exception(artistResponse.error?.message ?: "API error")
        val infoResponse = runCatching { api.getArtistInfo2(u, t, s, id).response }.getOrNull()
        val artist = artistResponse.artist ?: throw Exception("Artist not found")
        return artist.toAlbumArtistDetail(serverId, infoResponse?.artistInfo2, ::coverUrl)
    }

    override suspend fun getAlbumArtistTopSongs(id: String, artistName: String, limit: Int): List<Song> {
        val (u, t, s) = authParams()
        val response = api.getTopSongs(u, t, s, artistName, limit).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.topSongs?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
    }

    // ─── Songs ───────────────────────────────────────────────────────────────

    override suspend fun getSongList(query: SongListQuery): BasePaginatedResponse<List<Song>> {
        val (u, t, s) = authParams()
        // Songs by artist: Subsonic has no song-by-artist endpoint, so gather the artist's
        // albums (getArtist) and concatenate each album's songs (getAlbum, fetched in parallel).
        val songArtistId = query.albumArtistIds?.firstOrNull() ?: query.artistIds?.firstOrNull()
        if (!songArtistId.isNullOrBlank()) {
            val artistResponse = api.getArtist(u, t, s, songArtistId).response
            if (artistResponse.status != "ok") throw Exception(artistResponse.error?.message ?: "API error")
            val albumIds = artistResponse.artist?.album?.map { it.id } ?: emptyList()
            val all = coroutineScope {
                val albumIterator = albumIds.iterator()
                val iteratorMutex = Mutex()
                var nextAlbumIndex = 0
                suspend fun nextAlbum(): Pair<Int, String>? = iteratorMutex.withLock {
                    if (albumIterator.hasNext()) nextAlbumIndex++ to albumIterator.next() else null
                }
                List(minOf(4, albumIds.size)) {
                    async {
                        buildList {
                            while (true) {
                                val (albumIndex, albumId) = nextAlbum() ?: break
                                val albumResponse = api.getAlbum(u, t, s, albumId).response
                                if (albumResponse.status == "ok") {
                                    add(albumIndex to albumResponse.album?.toDomain(serverId, ::coverUrl)?.songs.orEmpty())
                                }
                            }
                        }
                    }
                }.awaitAll().flatten().sortedBy { it.first }.flatMap { it.second }
            }
            val sorted = sortSongs(all, query.sortBy, query.sortOrder)
            val page = sorted.drop(query.startIndex).take(query.limit)
            return BasePaginatedResponse(page, query.startIndex, sorted.size)
        }
        // Favorites: use getStarred2 (Subsonic doesn't accept favorite filter on song list)
        if (query.favorite == true) {
            val response = api.getStarred2(u, t, s, musicFolderId = query.musicFolderId).response
            if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
            val all = response.starred2?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
            val sorted = sortSongs(all, query.sortBy, query.sortOrder)
            val page = sorted.drop(query.startIndex).take(query.limit)
            return BasePaginatedResponse(page, query.startIndex, sorted.size)
        }
        // Genre filter: use getSongsByGenre-equivalent via search3 with genre? Subsonic has getSongsByGenre
        if (!query.genreIds.isNullOrEmpty()) {
            // Concatenate songs from each requested genre
            val all = query.genreIds.flatMap { genreId ->
                val response = api.getRandomSongs(u, t, s, size = 500, genre = genreId, musicFolderId = query.musicFolderId).response
                if (response.status != "ok") emptyList()
                else response.randomSongs?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
            }.distinctBy { it.id }
            val sorted = sortSongs(all, query.sortBy, query.sortOrder)
            val page = sorted.drop(query.startIndex).take(query.limit)
            return BasePaginatedResponse(page, query.startIndex, sorted.size)
        }
        // Search term: use search3
        if (!query.searchTerm.isNullOrBlank()) {
            val response = api.search3(u, t, s, query = query.searchTerm, songCount = query.limit,
                songOffset = query.startIndex, albumCount = 0, artistCount = 0,
                musicFolderId = query.musicFolderId).response
            if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
            val songs = response.searchResult3?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
            val sorted = sortSongs(songs, query.sortBy, query.sortOrder)
            return BasePaginatedResponse(sorted, query.startIndex, null)
        }
        // Fallback: search3 with empty term (returns sample of songs, server-defined order)
        val response = api.search3(u, t, s, query = "", songCount = query.limit,
            songOffset = query.startIndex, albumCount = 0, artistCount = 0,
            musicFolderId = query.musicFolderId).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val songs = response.searchResult3?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
        val sorted = sortSongs(songs, query.sortBy, query.sortOrder)
        return BasePaginatedResponse(sorted, query.startIndex, null)
    }

    private fun sortSongs(songs: List<Song>, sortBy: SongListSort, order: SortOrder): List<Song> {
        val comparator: Comparator<Song> = when (sortBy) {
            SongListSort.ALBUM -> compareBy { (it.album ?: "").lowercase() }
            SongListSort.ARTIST, SongListSort.ALBUM_ARTIST -> compareBy { it.artistName.lowercase() }
            SongListSort.DURATION -> compareBy { it.duration }
            SongListSort.PLAY_COUNT -> compareBy { it.playCount }
            SongListSort.YEAR, SongListSort.RELEASE_DATE -> compareBy { it.releaseYear ?: 0 }
            SongListSort.SORT_NAME -> compareBy { it.sortName.ifBlank { it.name }.lowercase() }
            SongListSort.RANDOM -> return songs.shuffled()
            SongListSort.RECENTLY_ADDED -> compareBy { it.createdAt }
            else -> compareBy { it.name.lowercase() }
        }
        return if (order == SortOrder.DESC) songs.sortedWith(comparator.reversed())
        else songs.sortedWith(comparator)
    }

    override suspend fun getSongDetail(id: String): Song {
        val (u, t, s) = authParams()
        val response = api.getSong(u, t, s, id).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.song?.toDomain(serverId, ::coverUrl) ?: throw Exception("Song not found")
    }

    override suspend fun getRandomSongs(limit: Int, musicFolderId: String?): List<Song> {
        val (u, t, s) = authParams()
        val response = api.getRandomSongs(u, t, s, size = limit, musicFolderId = musicFolderId).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.randomSongs?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
    }

    override suspend fun getSimilarSongs(id: String, limit: Int): List<Song> {
        val (u, t, s) = authParams()
        val response = api.getSimilarSongs2(u, t, s, id, limit).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.similarSongs2?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
    }

    override suspend fun getTopSongs(artistName: String, limit: Int): List<Song> {
        val (u, t, s) = authParams()
        val response = api.getTopSongs(u, t, s, artistName, limit).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.topSongs?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
    }

    // ─── Genres ──────────────────────────────────────────────────────────────

    override suspend fun getGenreList(query: GenreListQuery): BasePaginatedResponse<List<Genre>> {
        val (u, t, s) = authParams()
        val response = api.getGenres(u, t, s).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val genres = response.genres?.genre?.map { genre ->
            Genre(
                id = genre.value ?: "",
                name = genre.value ?: "",
                albumCount = genre.albumCount,
                songCount = genre.songCount,
                imageUrl = null,
                imageId = null,
                serverId = serverId,
                serverType = ServerType.SUBSONIC,
            )
        }?.sortedBy { it.name } ?: emptyList()
        return BasePaginatedResponse(genres, 0, genres.size)
    }

    // ─── Folders ─────────────────────────────────────────────────────────────

    override suspend fun getFolder(id: String, musicFolderId: String?): Folder {
        val (u, t, s) = authParams()
        val response = api.getMusicDirectory(u, t, s, id).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val dir = response.directory ?: throw Exception("Directory not found")
        val subfolders = dir.child.filter { it.isDir }.map { child ->
            Folder(id = child.id, name = child.title ?: child.album ?: "", parentId = dir.id,
                imageId = child.coverArt, imageUrl = coverUrl(child.coverArt), subfolders = null, songs = null,
                serverId = serverId, serverType = ServerType.SUBSONIC)
        }
        val songs = dir.child.filter { !it.isDir }.map { child ->
            // minimal song from directory entry
            Song(id = child.id, name = child.title ?: "", sortName = child.title ?: "",
                album = child.album, albumId = child.parent ?: "",
                albumArtistName = child.artist ?: "", albumArtists = emptyList(),
                artistName = child.artist ?: "", artists = emptyList(),
                bitDepth = null, bitRate = child.bitRate ?: 0, bpm = null, channels = null,
                comment = null, compilation = null, container = child.suffix,
                createdAt = "", discNumber = 0, discSubtitle = null,
                duration = child.duration ?: 0, explicitStatus = null, gain = null,
                genres = emptyList(), moods = emptyList(), imageId = child.coverArt, imageUrl = coverUrl(child.coverArt),
                lastPlayedAt = null, lyrics = null, mbzRecordingId = null,
                path = child.path, playCount = 0, releaseDate = null,
                releaseYear = child.year, sampleRate = null, size = child.size ?: 0,
                trackNumber = child.track ?: 0, updatedAt = "", userFavorite = false,
                userRating = null, serverId = serverId, serverType = ServerType.SUBSONIC)
        }
        return Folder(id = dir.id, name = dir.name ?: "", parentId = dir.parent,
            imageId = null, imageUrl = null, subfolders = subfolders, songs = songs,
            serverId = serverId, serverType = ServerType.SUBSONIC)
    }

    override suspend fun getMusicFolders(): List<MusicFolder> {
        val (u, t, s) = authParams()
        val response = api.getMusicFolders(u, t, s).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.musicFolders?.musicFolder?.map { MusicFolder(it.id, it.name ?: it.id) }
            ?: emptyList()
    }

    // ─── Playlists ───────────────────────────────────────────────────────────

    override suspend fun getPlaylistList(query: PlaylistListQuery): BasePaginatedResponse<List<Playlist>> {
        val (u, t, s) = authParams()
        val response = api.getPlaylists(u, t, s).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val all = response.playlists?.playlist?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
        val sorted = when (query.sortBy) {
            PlaylistListSort.NAME -> if (query.sortOrder == SortOrder.DESC) all.sortedByDescending { it.name } else all.sortedBy { it.name }
            PlaylistListSort.DURATION -> if (query.sortOrder == SortOrder.DESC) all.sortedByDescending { it.duration } else all.sortedBy { it.duration }
            PlaylistListSort.SONG_COUNT -> if (query.sortOrder == SortOrder.DESC) all.sortedByDescending { it.songCount } else all.sortedBy { it.songCount }
            else -> all.sortedBy { it.name }
        }
        val filtered = if (query.searchTerm != null)
            sorted.filter { it.name.contains(query.searchTerm, ignoreCase = true) }
        else sorted
        val page = filtered.drop(query.startIndex).take(query.limit)
        return BasePaginatedResponse(page, query.startIndex, filtered.size)
    }

    override suspend fun getPlaylistDetail(id: String): Playlist {
        val (u, t, s) = authParams()
        val response = api.getPlaylist(u, t, s, id).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.playlist?.toDomain(serverId, ::coverUrl) ?: throw Exception("Playlist not found")
    }

    override suspend fun getPlaylistSongs(id: String, startIndex: Int, limit: Int): BasePaginatedResponse<List<Song>> {
        val (u, t, s) = authParams()
        val response = api.getPlaylist(u, t, s, id).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val songs = response.playlist?.entry?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList()
        val page = songs.drop(startIndex).take(limit)
        return BasePaginatedResponse(page, startIndex, songs.size)
    }

    override suspend fun createPlaylist(name: String, comment: String?, public: Boolean?): String? {
        val (u, t, s) = authParams()
        val response = api.createPlaylist(u, t, s, name).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.playlist?.id
    }

    override suspend fun updatePlaylist(id: String, name: String?, comment: String?, public: Boolean?) {
        val (u, t, s) = authParams()
        api.updatePlaylist(u, t, s, playlistId = id, name = name, comment = comment, public = public)
    }

    override suspend fun deletePlaylist(id: String) {
        val (u, t, s) = authParams()
        api.deletePlaylist(u, t, s, id)
    }

    override suspend fun addSongsToPlaylist(playlistId: String, songIds: List<String>) {
        val (u, t, s) = authParams()
        api.updatePlaylist(u, t, s, playlistId = playlistId, songIdToAdd = songIds)
    }

    override suspend fun setPlaylistSongs(playlistId: String, songIds: List<String>) {
        val (u, t, s) = authParams()
        // Subsonic: create new playlist with songs (overwrite)
        api.updatePlaylist(u, t, s, playlistId = playlistId, songIdToAdd = songIds)
    }

    // ─── Radio ───────────────────────────────────────────────────────────────

    override suspend fun getRadioStations(): List<RadioStation> {
        val (u, t, s) = authParams()
        val response = api.getInternetRadioStations(u, t, s).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        return response.internetRadioStations?.internetRadioStation?.map { station ->
            RadioStation(id = station.id, name = station.name, streamUrl = station.streamUrl,
                homePageUrl = station.homePageUrl, imageUrl = null,
                serverId = serverId, serverType = ServerType.SUBSONIC)
        } ?: emptyList()
    }

    override suspend fun createRadioStation(name: String, streamUrl: String, homepageUrl: String?) {
        val (u, t, s) = authParams()
        api.createInternetRadioStation(u, t, s, streamUrl, name, homepageUrl)
    }

    override suspend fun updateRadioStation(id: String, name: String, streamUrl: String, homepageUrl: String?) {
        val (u, t, s) = authParams()
        api.updateInternetRadioStation(u, t, s, id, streamUrl, name, homepageUrl)
    }

    override suspend fun deleteRadioStation(id: String) {
        val (u, t, s) = authParams()
        api.deleteInternetRadioStation(u, t, s, id)
    }

    // ─── Favorites ───────────────────────────────────────────────────────────

    override suspend fun createFavorite(ids: List<String>, itemType: LibraryItem) {
        val (u, t, s) = authParams()
        when (itemType) {
            LibraryItem.SONG -> api.star(u, t, s, id = ids)
            LibraryItem.ALBUM -> api.star(u, t, s, albumId = ids)
            LibraryItem.ARTIST, LibraryItem.ALBUM_ARTIST -> api.star(u, t, s, artistId = ids)
            else -> api.star(u, t, s, id = ids)
        }
    }

    override suspend fun deleteFavorite(ids: List<String>, itemType: LibraryItem) {
        val (u, t, s) = authParams()
        when (itemType) {
            LibraryItem.SONG -> api.unstar(u, t, s, id = ids)
            LibraryItem.ALBUM -> api.unstar(u, t, s, albumId = ids)
            LibraryItem.ARTIST, LibraryItem.ALBUM_ARTIST -> api.unstar(u, t, s, artistId = ids)
            else -> api.unstar(u, t, s, id = ids)
        }
    }

    // ─── Search ──────────────────────────────────────────────────────────────

    override suspend fun search(query: SearchQuery): SearchResults {
        val (u, t, s) = authParams()
        val response = api.search3(u, t, s,
            query = query.searchTerm,
            artistCount = query.artistLimit,
            albumCount = query.albumLimit,
            songCount = query.songLimit,
            musicFolderId = query.musicFolderId,
        ).response
        if (response.status != "ok") throw Exception(response.error?.message ?: "API error")
        val result = response.searchResult3
        return SearchResults(
            albums = result?.album?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList(),
            artists = result?.artist?.map { it.toAlbumArtist(serverId, ::coverUrl) } ?: emptyList(),
            songs = result?.song?.map { it.toDomain(serverId, ::coverUrl) } ?: emptyList(),
        )
    }

    // ─── Server ──────────────────────────────────────────────────────────────

    override suspend fun getMusicFolderList(): List<MusicFolder> = getMusicFolders()

    override suspend fun getServerInfo(): Map<String, String> {
        val (u, t, s) = authParams()
        val response = api.ping(u, t, s).response
        return mapOf(
            "status" to response.status,
            "version" to response.version,
            "type" to (response.type ?: "subsonic"),
            "serverVersion" to (response.serverVersion ?: ""),
        )
    }

    // ─── Streaming ───────────────────────────────────────────────────────────

    fun coverUrl(coverArt: String?, size: Int = 300): String? {
        if (coverArt.isNullOrEmpty()) return null
        val s = salt()
        val t = token(credential, s)
        return "$serverUrl/rest/getCoverArt.view?id=$coverArt&u=$username&t=$t&s=$s&v=1.15.0&c=m-feishin&f=json&size=$size"
    }

    open override fun getStreamUrl(song: Song, bitRate: Int?, format: String?): String {
        val s = salt()
        val t = token(credential, s)
        val base = "$serverUrl/rest/stream.view"
        val params = buildString {
            append("id=${song.id}")
            append("&u=$username")
            append("&t=$t&s=$s")
            append("&v=1.15.0&c=m-feishin&f=json")
            if (bitRate != null) append("&maxBitRate=$bitRate")
            if (format != null) append("&format=$format")
            // Transcoded output has no length of its own; ask the server to send an estimated
            // Content-Length so the player can seek it and show its duration.
            if (bitRate != null || format != null) append("&estimateContentLength=true")
        }
        return "$base?$params"
    }

    override fun getImageUrl(itemId: String, itemType: LibraryItem, size: Int): String {
        val s = salt()
        val t = token(credential, s)
        return "$serverUrl/rest/getCoverArt.view?id=$itemId&u=$username&t=$t&s=$s&v=1.15.0&c=m-feishin&f=json&size=$size"
    }

    // ─── Lyrics ──────────────────────────────────────────────────────────────

    override suspend fun getLyrics(song: Song): Lyrics? {
        val (u, t, s) = authParams()
        // Try structured lyrics first (OpenSubsonic extension)
        val structuredResponse = runCatching {
            api.getLyricsBySongId(u, t, s, song.id).response
        }.getOrNull()
        val structured = structuredResponse?.lyricsList?.structuredLyrics?.firstOrNull()
        if (structured != null) {
            return if (structured.synced) {
                Lyrics(plain = null, synced = structured.line.map { line ->
                    LyricLine(line.start, line.value)
                })
            } else {
                Lyrics(plain = structured.line.joinToString("\n") { it.value }, synced = null)
            }
        }
        // Fallback to plain lyrics
        val plainResponse = runCatching {
            api.getLyrics(u, t, s, artist = song.artistName, title = song.name).response
        }.getOrNull()
        val plain = plainResponse?.lyrics?.value
        return if (plain != null) Lyrics(plain = plain, synced = null) else null
    }
}

// ─── Normalization extensions ─────────────────────────────────────────────────

private fun SsAlbumEntry.toDomain(serverId: String, coverUrl: (String?) -> String?): Album = Album(
    id = id, name = name ?: title ?: "", sortName = sortName ?: name ?: title ?: "",
    albumArtistName = artist ?: "",
    albumArtists = artists?.takeIf { it.isNotEmpty() }?.map { RelatedArtist(it.id, null, null, it.name, false, null) }
        ?: if (artist != null) listOf(RelatedArtist(artistId ?: "", null, null, artist ?: "", false, null)) else emptyList(),
    artists = artists?.map { RelatedArtist(it.id, null, null, it.name, false, null) } ?: emptyList(),
    comment = null, createdAt = created ?: "",
    duration = duration, explicitStatus = null,
    genres = genres?.map { Genre(it.name, it.name, null, null, null, null, serverId, ServerType.SUBSONIC) }
        ?: if (genre != null) listOf(Genre(genre ?: "", genre ?: "", null, null, null, null, serverId, ServerType.SUBSONIC)) else emptyList(),
    imageId = coverArt, imageUrl = coverUrl(coverArt), isCompilation = isCompilation, lastPlayedAt = null,
    mbzId = musicBrainzId, originalYear = year,
    playCount = playCount?.toInt(), releaseDate = releaseDate?.toIso(), releaseType = releaseTypes?.firstOrNull(),
    releaseYear = year, size = null, songCount = songCount, songs = null,
    updatedAt = "", userFavorite = !starred.isNullOrEmpty(), userRating = userRating, version = null,
    serverId = serverId, serverType = ServerType.SUBSONIC,
)

private fun SsAlbum.toDomain(serverId: String, coverUrl: (String?) -> String?): Album = Album(
    id = id, name = name ?: "", sortName = sortName ?: name ?: "",
    albumArtistName = artist ?: "",
    albumArtists = artists?.takeIf { it.isNotEmpty() }?.map { RelatedArtist(it.id, null, null, it.name, false, null) }
        ?: if (artist != null) listOf(RelatedArtist(artistId ?: "", null, null, artist ?: "", false, null)) else emptyList(),
    artists = artists?.map { RelatedArtist(it.id, null, null, it.name, false, null) } ?: emptyList(),
    comment = null, createdAt = created ?: "",
    duration = duration, explicitStatus = null,
    genres = genres?.map { Genre(it.name, it.name, null, null, null, null, serverId, ServerType.SUBSONIC) }
        ?: if (genre != null) listOf(Genre(genre ?: "", genre ?: "", null, null, null, null, serverId, ServerType.SUBSONIC)) else emptyList(),
    imageId = coverArt, imageUrl = coverUrl(coverArt), isCompilation = isCompilation, lastPlayedAt = null,
    mbzId = musicBrainzId, originalYear = year,
    playCount = playCount?.toInt(), releaseDate = releaseDate?.toIso(), releaseType = null,
    releaseYear = year, size = null, songCount = songCount,
    songs = song.map { it.toDomain(serverId, coverUrl) },
    updatedAt = "", userFavorite = !starred.isNullOrEmpty(), userRating = userRating, version = null,
    serverId = serverId, serverType = ServerType.SUBSONIC,
)

private fun SsPartialDate.toIso(): String? {
    if (year == null) return null
    return buildString {
        append(year)
        if (month != null) append("-${month.toString().padStart(2, '0')}")
        if (day != null) append("-${day.toString().padStart(2, '0')}")
    }
}

private fun SsSong.toDomain(serverId: String, coverUrl: (String?) -> String?): Song = Song(
    id = id, name = title ?: "", sortName = sortName ?: title ?: "",
    album = album, albumId = albumId ?: parent ?: "",
    albumArtistName = albumArtist ?: artist ?: "",
    albumArtists = albumArtists?.map { RelatedArtist(it.id, null, null, it.name, false, null) }
        ?: emptyList(),
    artistName = artist ?: "",
    artists = artists?.takeIf { it.isNotEmpty() }?.map { RelatedArtist(it.id, null, null, it.name, false, null) }
        ?: if (artist != null) listOf(RelatedArtist(artistId ?: "", null, null, artist ?: "", false, null)) else emptyList(),
    bitDepth = bitDepth, bitRate = bitRate ?: 0, bpm = bpm, channels = channelCount,
    comment = comment, compilation = null, container = suffix,
    createdAt = created ?: "", discNumber = discNumber ?: 0, discSubtitle = null,
    duration = duration ?: 0, explicitStatus = null,
    gain = replayGain?.let { GainInfo(it.albumGain, it.trackGain) },
    genres = genres?.map { Genre(it.name, it.name, null, null, null, null, serverId, ServerType.SUBSONIC) }
        ?: if (genre != null) listOf(Genre(genre ?: "", genre ?: "", null, null, null, null, serverId, ServerType.SUBSONIC)) else emptyList(),
    moods = moods ?: emptyList(),
    imageId = coverArt, imageUrl = coverUrl(coverArt), lastPlayedAt = lastPlayed,
    lyrics = null, mbzRecordingId = musicBrainzId,
    path = path, playCount = playCount?.toInt() ?: 0,
    releaseDate = null, releaseYear = year, sampleRate = samplingRate,
    size = size ?: 0, trackNumber = track ?: 0, updatedAt = "",
    userFavorite = !starred.isNullOrEmpty(), userRating = userRating,
    serverId = serverId, serverType = ServerType.SUBSONIC,
)

private fun SsArtistEntry.toAlbumArtist(serverId: String, coverUrl: (String?) -> String?): AlbumArtist = AlbumArtist(
    id = id, name = name, albumCount = null, biography = null, duration = null,
    genres = emptyList(), imageId = coverArt, imageUrl = coverUrl(coverArt), lastPlayedAt = null,
    mbz = null, playCount = null, similarArtists = null, songCount = null,
    userFavorite = false, userRating = null, serverId = serverId, serverType = ServerType.SUBSONIC,
)

private fun SsArtist.toAlbumArtist(serverId: String, coverUrl: (String?) -> String?): AlbumArtist = AlbumArtist(
    id = id, name = name, albumCount = albumCount, biography = biography, duration = null,
    genres = emptyList(), imageId = coverArt, imageUrl = coverUrl(coverArt), lastPlayedAt = null,
    mbz = musicBrainzId, playCount = null, similarArtists = null, songCount = null,
    userFavorite = !starred.isNullOrEmpty(), userRating = userRating,
    serverId = serverId, serverType = ServerType.SUBSONIC,
)

private fun SsArtist.toAlbumArtistDetail(serverId: String, info: SsArtistInfo?, coverUrl: (String?) -> String?): AlbumArtist = AlbumArtist(
    id = id, name = name, albumCount = albumCount,
    biography = info?.biography ?: biography, duration = null, genres = emptyList(),
    imageId = coverArt, imageUrl = info?.largeImageUrl ?: info?.mediumImageUrl ?: info?.smallImageUrl ?: coverUrl(coverArt),
    lastPlayedAt = null, mbz = musicBrainzId, playCount = null,
    similarArtists = info?.similarArtist?.map { RelatedArtist(it.id, it.coverArt, coverUrl(it.coverArt), it.name, false, null) },
    songCount = null, userFavorite = !starred.isNullOrEmpty(), userRating = userRating,
    serverId = serverId, serverType = ServerType.SUBSONIC,
)

private fun SsPlaylistEntry.toDomain(serverId: String, coverUrl: (String?) -> String?): Playlist = Playlist(
    id = id, name = name, description = comment, duration = duration,
    genres = emptyList(), imageId = coverArt, imageUrl = coverUrl(coverArt),
    owner = owner, ownerId = null, public = public,
    isSmart = rules != null,
    rulesJson = rules?.toString(),
    size = null, songCount = songCount, serverId = serverId, serverType = ServerType.SUBSONIC,
)

private fun SsPlaylist.toDomain(serverId: String, coverUrl: (String?) -> String?): Playlist = Playlist(
    id = id, name = name, description = comment, duration = duration,
    genres = emptyList(), imageId = coverArt, imageUrl = coverUrl(coverArt),
    owner = owner, ownerId = null, public = public,
    isSmart = rules != null,
    rulesJson = rules?.toString(),
    size = null, songCount = songCount, serverId = serverId, serverType = ServerType.SUBSONIC,
)
