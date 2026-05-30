package com.devop.m_feishin.data.api.navidrome

import com.devop.m_feishin.data.api.subsonic.SubsonicApi
import com.devop.m_feishin.data.api.subsonic.SubsonicRepository
import com.devop.m_feishin.domain.model.*
import java.security.MessageDigest

/**
 * Navidrome extends OpenSubsonic. Most operations delegate to SubsonicRepository.
 * Navidrome-specific: smart playlists, user management, tags, ratings.
 */
class NavidromeRepository(
    api: SubsonicApi,
    serverUrl: String,
    username: String,
    credential: String,
    serverId: String,
) : SubsonicRepository(api, serverUrl, username, credential, serverId) {

    override fun getStreamUrl(song: Song, bitRate: Int?, format: String?): String {
        // Navidrome uses same OpenSubsonic stream endpoint
        return super.getStreamUrl(song, bitRate, format)
    }

    // Navidrome reports server type as "Navidrome" in ping; inherits all Subsonic endpoints
    // Navidrome-specific features (smart playlists, etc.) are handled via
    // standard OpenSubsonic endpoints with extra parameters.
}
