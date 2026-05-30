package com.devop.m_feishin.data.api.jellyfin

import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.domain.repository.MusicRepository

private const val TICKS_PER_SECOND = 10_000_000L

class JellyfinRepository(
    private val api: JellyfinApi,
    private val serverUrl: String,
    private val userId: String,
    private val token: String,
    private val serverId: String,
) : MusicRepository {

    override suspend fun authenticate(url: String, username: String, password: String): AuthenticationResponse {
        val authHeader = buildString {
            append("""MediaBrowser Client="m-feishin", Device="Android", DeviceId="m-feishin-android", Version="1.0"""")
        }
        val response = api.authenticate(authHeader, mapOf("Username" to username, "Pw" to password))
        return AuthenticationResponse(
            credential = response.accessToken,
            isAdmin = response.user?.policy?.isAdministrator,
            ndCredential = null,
            userId = response.user?.id,
            username = response.user?.name ?: username,
        )
    }

    // ─── Albums ──────────────────────────────────────────────────────────────

    override suspend fun getAlbumList(query: AlbumListQuery): BasePaginatedResponse<List<Album>> {
        val sortBy = when (query.sortBy) {
            AlbumListSort.NAME, AlbumListSort.SORT_NAME -> "SortName"
            AlbumListSort.ALBUM_ARTIST -> "AlbumArtist,SortName"
            AlbumListSort.RECENTLY_ADDED -> "DateCreated,SortName"
            AlbumListSort.PLAY_COUNT -> "PlayCount,SortName"
            AlbumListSort.RANDOM -> "Random"
            AlbumListSort.RELEASE_DATE -> "PremiereDate,ProductionYear,SortName"
            AlbumListSort.COMMUNITY_RATING -> "CommunityRating,SortName"
            AlbumListSort.CRITIC_RATING -> "CriticRating,SortName"
            else -> "SortName"
        }
        val filters = when {
            query.favorite == true -> "IsFavorite"
            else -> null
        }
        val response = api.getItems(
            userId = userId, token = token,
            includeItemTypes = "MusicAlbum",
            sortBy = sortBy,
            sortOrder = if (query.sortOrder == SortOrder.DESC) "Descending" else "Ascending",
            limit = query.limit, startIndex = query.startIndex,
            searchTerm = query.searchTerm,
            filters = filters,
            albumArtistIds = query.artistIds?.joinToString(","),
            genreIds = query.genreIds?.joinToString(","),
        )
        return BasePaginatedResponse(
            items = response.items.map { it.toAlbum(serverId, serverUrl, token) },
            startIndex = response.startIndex,
            totalRecordCount = response.totalRecordCount,
        )
    }

    override suspend fun getAlbumDetail(id: String): Album {
        val item = api.getItem(userId, id, token)
        val songs = api.getItems(
            userId = userId, token = token,
            includeItemTypes = "Audio",
            sortBy = "ParentIndexNumber,IndexNumber,SortName",
            sortOrder = "Ascending",
            parentId = id, limit = 500, startIndex = 0,
        )
        return item.toAlbum(serverId, serverUrl, token, songs.items.map { it.toSong(serverId, serverUrl, token) })
    }

    override suspend fun getAlbumInfo(id: String): Pair<String?, String?> = Pair(null, null)

    // ─── Artists ─────────────────────────────────────────────────────────────

    override suspend fun getArtistList(query: ArtistListQuery): BasePaginatedResponse<List<AlbumArtist>> {
        val sortBy = when (query.sortBy) {
            ArtistListSort.NAME -> "SortName"
            ArtistListSort.RECENTLY_ADDED -> "DateCreated"
            ArtistListSort.RANDOM -> "Random"
            else -> "SortName"
        }
        val response = api.getItems(
            userId = userId, token = token,
            includeItemTypes = "MusicArtist",
            sortBy = sortBy,
            sortOrder = if (query.sortOrder == SortOrder.DESC) "Descending" else "Ascending",
            limit = query.limit, startIndex = query.startIndex,
            searchTerm = query.searchTerm,
        )
        return BasePaginatedResponse(
            items = response.items.map { it.toAlbumArtist(serverId, serverUrl, token) },
            startIndex = response.startIndex,
            totalRecordCount = response.totalRecordCount,
        )
    }

    override suspend fun getAlbumArtistList(query: AlbumArtistListQuery): BasePaginatedResponse<List<AlbumArtist>> {
        val sortBy = when (query.sortBy) {
            AlbumArtistListSort.NAME -> "SortName"
            AlbumArtistListSort.RECENTLY_ADDED -> "DateCreated"
            AlbumArtistListSort.RANDOM -> "Random"
            else -> "SortName"
        }
        val filters = when {
            query.favorite == true -> "IsFavorite"
            else -> null
        }
        val response = api.getItems(
            userId = userId, token = token,
            includeItemTypes = "MusicArtist",
            sortBy = sortBy,
            sortOrder = if (query.sortOrder == SortOrder.DESC) "Descending" else "Ascending",
            limit = query.limit, startIndex = query.startIndex,
            searchTerm = query.searchTerm, filters = filters,
        )
        return BasePaginatedResponse(
            items = response.items.map { it.toAlbumArtist(serverId, serverUrl, token) },
            startIndex = response.startIndex,
            totalRecordCount = response.totalRecordCount,
        )
    }

    override suspend fun getAlbumArtistDetail(id: String): AlbumArtist {
        val item = api.getItem(userId, id, token)
        val similar = runCatching {
            api.getSimilarArtists(token, id, userId).items.map { RelatedArtist(it.id, it.id.takeIf { _ -> it.imageTags?.containsKey("Primary") == true }, null, it.name, it.userData?.isFavorite == true, null) }
        }.getOrElse { emptyList() }
        return item.toAlbumArtist(serverId, serverUrl, token, similar)
    }

    override suspend fun getAlbumArtistTopSongs(id: String, artistName: String, limit: Int): List<Song> {
        val response = api.getItems(
            userId = userId, token = token,
            includeItemTypes = "Audio",
            sortBy = "PlayCount,SortName",
            sortOrder = "Descending",
            artistIds = id,
            limit = limit, startIndex = 0,
        )
        return response.items.map { it.toSong(serverId, serverUrl, token) }
    }

    // ─── Songs ───────────────────────────────────────────────────────────────

    override suspend fun getSongList(query: SongListQuery): BasePaginatedResponse<List<Song>> {
        val sortBy = when (query.sortBy) {
            SongListSort.NAME, SongListSort.SORT_NAME -> "SortName"
            SongListSort.ALBUM -> "Album,SortName"
            SongListSort.ALBUM_ARTIST -> "AlbumArtist,Album,ParentIndexNumber,IndexNumber"
            SongListSort.ARTIST -> "Artist,Album,SortName"
            SongListSort.DURATION -> "Runtime,SortName"
            SongListSort.PLAY_COUNT -> "PlayCount,SortName"
            SongListSort.RECENTLY_ADDED -> "DateCreated,SortName"
            SongListSort.RECENTLY_PLAYED -> "DatePlayed,SortName"
            SongListSort.RELEASE_DATE -> "PremiereDate,AlbumArtist,Album,ParentIndexNumber,IndexNumber"
            SongListSort.RANDOM -> "Random"
            else -> "SortName"
        }
        val filters = when {
            query.favorite == true -> "IsFavorite"
            else -> null
        }
        val response = api.getItems(
            userId = userId, token = token,
            includeItemTypes = "Audio",
            sortBy = sortBy,
            sortOrder = if (query.sortOrder == SortOrder.DESC) "Descending" else "Ascending",
            limit = query.limit, startIndex = query.startIndex,
            searchTerm = query.searchTerm, filters = filters,
            albumArtistIds = query.albumArtistIds?.joinToString(","),
            artistIds = query.artistIds?.joinToString(","),
            albumIds = query.albumIds?.joinToString(","),
            genreIds = query.genreIds?.joinToString(","),
        )
        return BasePaginatedResponse(
            items = response.items.map { it.toSong(serverId, serverUrl, token) },
            startIndex = response.startIndex,
            totalRecordCount = response.totalRecordCount,
        )
    }

    override suspend fun getSongDetail(id: String): Song {
        return api.getItem(userId, id, token).toSong(serverId, serverUrl, token)
    }

    override suspend fun getRandomSongs(limit: Int, musicFolderId: String?): List<Song> {
        val response = api.getItems(
            userId = userId, token = token,
            includeItemTypes = "Audio",
            sortBy = "Random", limit = limit, startIndex = 0,
        )
        return response.items.map { it.toSong(serverId, serverUrl, token) }
    }

    override suspend fun getSimilarSongs(id: String, limit: Int): List<Song> {
        val response = api.getSimilarItems(token, id, userId, limit)
        return response.items.map { it.toSong(serverId, serverUrl, token) }
    }

    override suspend fun getTopSongs(artistName: String, limit: Int): List<Song> {
        val response = api.getItems(
            userId = userId, token = token,
            includeItemTypes = "Audio",
            sortBy = "PlayCount", sortOrder = "Descending",
            searchTerm = null, limit = limit, startIndex = 0,
        )
        return response.items.map { it.toSong(serverId, serverUrl, token) }
    }

    // ─── Genres ──────────────────────────────────────────────────────────────

    override suspend fun getGenreList(query: GenreListQuery): BasePaginatedResponse<List<Genre>> {
        val response = api.getGenres(token, userId)
        val genres = response.items.map { genre ->
            Genre(id = genre.id, name = genre.name, albumCount = null, songCount = null,
                imageUrl = null, imageId = null, serverId = serverId, serverType = ServerType.JELLYFIN)
        }
        return BasePaginatedResponse(genres, 0, response.totalRecordCount)
    }

    // ─── Folders ─────────────────────────────────────────────────────────────

    override suspend fun getFolder(id: String, musicFolderId: String?): Folder {
        val item = api.getItem(userId, id, token)
        val children = api.getItems(
            userId = userId, token = token, parentId = id,
            limit = 500, startIndex = 0,
        )
        val subfolders = children.items.filter { it.type == "Folder" || it.type == "MusicAlbum" }
            .map { child ->
                Folder(id = child.id, name = child.name, parentId = id,
                    imageId = if (child.imageTags?.containsKey("Primary") == true) child.id else null,
                    imageUrl = null, subfolders = null, songs = null,
                    serverId = serverId, serverType = ServerType.JELLYFIN)
            }
        val songs = children.items.filter { it.type == "Audio" }
            .map { it.toSong(serverId, serverUrl, token) }
        return Folder(id = item.id, name = item.name, parentId = null,
            imageId = if (item.imageTags?.containsKey("Primary") == true) item.id else null,
            imageUrl = null, subfolders = subfolders, songs = songs,
            serverId = serverId, serverType = ServerType.JELLYFIN)
    }

    override suspend fun getMusicFolders(): List<MusicFolder> {
        val response = api.getViews(userId, token)
        return response.items
            .filter { it.type == "CollectionFolder" || it.type == "UserView" }
            .map { MusicFolder(it.id, it.name) }
    }

    // ─── Playlists ───────────────────────────────────────────────────────────

    override suspend fun getPlaylistList(query: PlaylistListQuery): BasePaginatedResponse<List<Playlist>> {
        val response = api.getPlaylists(token, userId)
        val sorted = when (query.sortBy) {
            PlaylistListSort.NAME -> if (query.sortOrder == SortOrder.DESC) response.items.sortedByDescending { it.name } else response.items.sortedBy { it.name }
            else -> response.items.sortedBy { it.name }
        }
        val filtered = if (query.searchTerm != null) sorted.filter { it.name.contains(query.searchTerm, ignoreCase = true) } else sorted
        val page = filtered.drop(query.startIndex).take(query.limit)
        return BasePaginatedResponse(page.map { it.toPlaylist(serverId) }, query.startIndex, filtered.size)
    }

    override suspend fun getPlaylistDetail(id: String): Playlist {
        val item = api.getItem(userId, id, token)
        return item.toPlaylist(serverId)
    }

    override suspend fun getPlaylistSongs(id: String, startIndex: Int, limit: Int): BasePaginatedResponse<List<Song>> {
        val response = api.getItems(
            userId = userId, token = token,
            parentId = id, includeItemTypes = "Audio",
            sortBy = "IndexNumber", limit = limit, startIndex = startIndex,
            fields = "AudioInfo,Genres,MediaSources,SortName,ParentId,Path",
        )
        return BasePaginatedResponse(
            items = response.items.map { it.toSong(serverId, serverUrl, token) },
            startIndex = response.startIndex,
            totalRecordCount = response.totalRecordCount,
        )
    }

    override suspend fun createPlaylist(name: String, comment: String?, public: Boolean?): String? {
        val response = api.createPlaylist(token, userId, JfCreatePlaylistBody(name = name))
        return response.id.ifEmpty { null }
    }

    override suspend fun updatePlaylist(id: String, name: String?, comment: String?, public: Boolean?) {
        // Jellyfin doesn't have a simple update; use deletePlaylist+create or just update via POST
    }

    override suspend fun deletePlaylist(id: String) {
        // Jellyfin: delete item — use Items/{itemId} DELETE
    }

    override suspend fun addSongsToPlaylist(playlistId: String, songIds: List<String>) {
        api.addToPlaylist(token, playlistId, songIds.joinToString(","), userId)
    }

    override suspend fun setPlaylistSongs(playlistId: String, songIds: List<String>) {
        addSongsToPlaylist(playlistId, songIds)
    }

    // ─── Radio ───────────────────────────────────────────────────────────────

    override suspend fun getRadioStations(): List<RadioStation> = emptyList()
    override suspend fun createRadioStation(name: String, streamUrl: String, homepageUrl: String?) {}
    override suspend fun updateRadioStation(id: String, name: String, streamUrl: String, homepageUrl: String?) {}
    override suspend fun deleteRadioStation(id: String) {}

    // ─── Favorites ───────────────────────────────────────────────────────────

    override suspend fun createFavorite(ids: List<String>, itemType: LibraryItem) {
        ids.forEach { api.markFavorite(token, userId, it) }
    }

    override suspend fun deleteFavorite(ids: List<String>, itemType: LibraryItem) {
        ids.forEach { api.unmarkFavorite(token, userId, it) }
    }

    // ─── Search ──────────────────────────────────────────────────────────────

    override suspend fun search(query: SearchQuery): SearchResults {
        val albumsDeferred = api.getItems(
            userId = userId, token = token, includeItemTypes = "MusicAlbum",
            sortBy = "SortName", searchTerm = query.searchTerm, limit = query.albumLimit, startIndex = 0,
        )
        val artistsDeferred = api.getItems(
            userId = userId, token = token, includeItemTypes = "MusicArtist",
            sortBy = "SortName", searchTerm = query.searchTerm, limit = query.artistLimit, startIndex = 0,
        )
        val songsDeferred = api.getItems(
            userId = userId, token = token, includeItemTypes = "Audio",
            sortBy = "SortName", searchTerm = query.searchTerm, limit = query.songLimit, startIndex = 0,
        )
        return SearchResults(
            albums = albumsDeferred.items.map { it.toAlbum(serverId, serverUrl, token) },
            artists = artistsDeferred.items.map { it.toAlbumArtist(serverId, serverUrl, token) },
            songs = songsDeferred.items.map { it.toSong(serverId, serverUrl, token) },
        )
    }

    // ─── Server ──────────────────────────────────────────────────────────────

    override suspend fun getMusicFolderList(): List<MusicFolder> = getMusicFolders()

    override suspend fun getServerInfo(): Map<String, String> = mapOf("type" to "jellyfin")

    // ─── Streaming ───────────────────────────────────────────────────────────

    override fun getStreamUrl(song: Song, bitRate: Int?, format: String?): String {
        return buildString {
            append("$serverUrl/Audio/${song.id}/stream")
            append("?static=true")
            append("&api_key=$token")
            if (bitRate != null) append("&audioBitRate=$bitRate")
            if (format != null) append("&audioCodec=$format")
        }
    }

    override fun getImageUrl(itemId: String, itemType: LibraryItem, size: Int): String {
        return "$serverUrl/Items/$itemId/Images/Primary?width=$size&quality=90&api_key=$token"
    }

    // ─── Lyrics ──────────────────────────────────────────────────────────────

    override suspend fun getLyrics(song: Song): Lyrics? {
        val response = runCatching { api.getLyrics(token, song.id) }.getOrNull() ?: return null
        return if (response.lyrics.isEmpty()) null
        else if (response.metadata?.isSynced == true) {
            Lyrics(plain = null, synced = response.lyrics.map { LyricLine(it.start?.div(10000L), it.text) })
        } else {
            Lyrics(plain = response.lyrics.joinToString("\n") { it.text }, synced = null)
        }
    }
}

// ─── Normalization ────────────────────────────────────────────────────────────

private fun JfItem.toSong(serverId: String, serverUrl: String, token: String): Song {
    val source = mediaSources?.firstOrNull()
    val audioStream = source?.mediaStreams?.firstOrNull { it.type == "Audio" }
    val durationSec = (runTimeTicks ?: 0L) / TICKS_PER_SECOND
    val imageId = if (imageTags?.containsKey("Primary") == true) id
    else if (!albumPrimaryImageTag.isNullOrEmpty() && !albumId.isNullOrEmpty()) albumId
    else null

    return Song(
        id = id, name = name, sortName = sortName ?: name,
        album = album, albumId = albumId ?: "",
        albumArtistName = albumArtist ?: albumArtists.firstOrNull()?.name ?: "",
        albumArtists = albumArtists.map { RelatedArtist(it.id, it.id, null, it.name, false, null) },
        artistName = artistItems.firstOrNull()?.name ?: albumArtist ?: "",
        artists = artistItems.map { RelatedArtist(it.id, it.id, null, it.name, false, null) }
            .ifEmpty { albumArtists.map { RelatedArtist(it.id, it.id, null, it.name, false, null) } },
        bitDepth = audioStream?.bitDepth, bitRate = ((audioStream?.bitRate ?: 0L) / 1000L).toInt(),
        bpm = null, channels = audioStream?.channels, comment = null, compilation = null,
        container = source?.container, createdAt = dateCreated ?: "",
        discNumber = parentIndexNumber ?: 0, discSubtitle = null,
        duration = durationSec.toInt(), explicitStatus = null, gain = null,
        genres = genreItems.map { Genre(it.id, it.name, null, null, null, null, serverId, ServerType.JELLYFIN) }
            .ifEmpty { genres.map { Genre(it, it, null, null, null, null, serverId, ServerType.JELLYFIN) } },
        moods = emptyList(),
        imageId = imageId, imageUrl = imageId?.let { "$serverUrl/Items/$it/Images/Primary?width=300&api_key=$token" },
        lastPlayedAt = userData?.lastPlayedDate, lyrics = null, mbzRecordingId = null,
        path = source?.path, playCount = userData?.playCount ?: 0,
        releaseDate = premiereDate, releaseYear = productionYear,
        sampleRate = audioStream?.sampleRate, size = source?.size ?: 0,
        trackNumber = indexNumber ?: 0, updatedAt = "",
        userFavorite = userData?.isFavorite == true, userRating = userData?.userRating?.toInt(),
        serverId = serverId, serverType = ServerType.JELLYFIN,
    )
}

private fun JfItem.toAlbum(serverId: String, serverUrl: String, token: String, songs: List<Song>? = null): Album {
    val imageId = if (imageTags?.containsKey("Primary") == true) id else null
    val (releaseDate, releaseYear) = jfPremiereFields(premiereDate, productionYear)
    return Album(
        id = id, name = name, sortName = sortName ?: name,
        albumArtistName = albumArtist ?: albumArtists.firstOrNull()?.name ?: "",
        albumArtists = albumArtists.map { RelatedArtist(it.id, it.id, null, it.name, false, null) },
        artists = albumArtists.map { RelatedArtist(it.id, it.id, null, it.name, false, null) },
        comment = overview, createdAt = dateCreated ?: "",
        duration = ((cumulativeRunTimeTicks ?: runTimeTicks ?: 0L) / TICKS_PER_SECOND).toInt(),
        explicitStatus = null,
        genres = genreItems.map { Genre(it.id, it.name, null, null, null, null, serverId, ServerType.JELLYFIN) }
            .ifEmpty { genres.map { Genre(it, it, null, null, null, null, serverId, ServerType.JELLYFIN) } },
        imageId = imageId, imageUrl = imageId?.let { "$serverUrl/Items/$it/Images/Primary?width=300&api_key=$token" },
        isCompilation = null, lastPlayedAt = userData?.lastPlayedDate,
        mbzId = null, originalYear = productionYear ?: 0,
        playCount = userData?.playCount, releaseDate = releaseDate, releaseType = null,
        releaseYear = releaseYear, size = null, songCount = childCount ?: songCount,
        songs = songs, updatedAt = "",
        userFavorite = userData?.isFavorite == true, userRating = userData?.userRating?.toInt(),
        version = null, serverId = serverId, serverType = ServerType.JELLYFIN,
    )
}

private fun JfItem.toAlbumArtist(serverId: String, serverUrl: String, token: String, similarArtists: List<RelatedArtist>? = null): AlbumArtist {
    val imageId = if (imageTags?.containsKey("Primary") == true) id else null
    return AlbumArtist(
        id = id, name = name, albumCount = childCount,
        biography = overview, duration = null, genres = emptyList(),
        imageId = imageId, imageUrl = imageId?.let { "$serverUrl/Items/$it/Images/Primary?width=300&api_key=$token" },
        lastPlayedAt = userData?.lastPlayedDate, mbz = null, playCount = userData?.playCount,
        similarArtists = similarArtists, songCount = null,
        userFavorite = userData?.isFavorite == true, userRating = userData?.userRating?.toInt(),
        serverId = serverId, serverType = ServerType.JELLYFIN,
    )
}

private fun JfItem.toPlaylist(serverId: String): Playlist = Playlist(
    id = id, name = name, description = overview, duration = null,
    genres = emptyList(), imageId = if (imageTags?.containsKey("Primary") == true) id else null,
    imageUrl = null, owner = null, ownerId = null, public = null,
    isSmart = false, rulesJson = null,
    size = null, songCount = childCount, serverId = serverId, serverType = ServerType.JELLYFIN,
)

private fun jfPremiereFields(premiereDate: String?, productionYear: Int?): Pair<String?, Int?> {
    val year = premiereDate?.let {
        runCatching { it.substring(0, 4).toInt() }.getOrNull()
    } ?: productionYear
    return Pair(premiereDate, year)
}
