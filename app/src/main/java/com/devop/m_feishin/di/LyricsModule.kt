package com.devop.m_feishin.di

import com.devop.m_feishin.BuildConfig
import com.devop.m_feishin.data.lyrics.GeniusProvider
import com.devop.m_feishin.data.lyrics.LrcLibApi
import com.devop.m_feishin.data.lyrics.LrcLibProvider
import com.devop.m_feishin.data.lyrics.LyricSource
import com.devop.m_feishin.data.lyrics.NetEaseApi
import com.devop.m_feishin.data.lyrics.NetEaseProvider
import com.devop.m_feishin.data.lyrics.RemoteLyricProvider
import com.devop.m_feishin.data.lyrics.SimpMusicApi
import com.devop.m_feishin.data.lyrics.SimpMusicProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LyricsModule {

    private const val UA = "m-feishin/1.0 (Android; +https://github.com/jeffvli/feishin)"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    @Named("lyrics")
    fun provideLyricsHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor { msg -> android.util.Log.d("M-LyricsHttp", msg) }
            .apply { level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE }
        return OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", UA)
                    .header("Accept", "application/json, text/plain, */*")
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(logging)
            .build()
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideLyricsJson(): Json = json

    @Provides
    @Singleton
    fun provideLrcLibApi(@Named("lyrics") client: OkHttpClient): LrcLibApi =
        retrofit("https://lrclib.net/", client).create(LrcLibApi::class.java)

    @Provides
    @Singleton
    fun provideNetEaseApi(@Named("lyrics") client: OkHttpClient): NetEaseApi =
        retrofit("https://music.163.com/", client).create(NetEaseApi::class.java)

    @Provides
    @Singleton
    fun provideSimpMusicApi(@Named("lyrics") client: OkHttpClient): SimpMusicApi =
        retrofit("https://api-lyrics.simpmusic.org/", client).create(SimpMusicApi::class.java)

    @Provides
    @IntoMap
    @LyricProviderKey(LyricSource.LRCLIB)
    fun provideLrcLibProvider(api: LrcLibApi): RemoteLyricProvider = LrcLibProvider(api)

    @Provides
    @IntoMap
    @LyricProviderKey(LyricSource.NETEASE)
    fun provideNetEaseProvider(api: NetEaseApi): RemoteLyricProvider = NetEaseProvider(api)

    @Provides
    @IntoMap
    @LyricProviderKey(LyricSource.SIMPMUSIC)
    fun provideSimpMusicProvider(api: SimpMusicApi): RemoteLyricProvider = SimpMusicProvider(api)

    @Provides
    @IntoMap
    @LyricProviderKey(LyricSource.GENIUS)
    fun provideGeniusProvider(@Named("lyrics") client: OkHttpClient, json: Json): RemoteLyricProvider =
        GeniusProvider(client, json)
}
