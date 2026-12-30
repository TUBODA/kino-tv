package com.kino.tv

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.data.SessionStore
import com.kino.tv.core.network.JellyfinApiClient
import com.kino.tv.core.network.UdpServerDiscovery
import com.kino.tv.feature.music.MusicPlayerController
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath

/**
 * Lightweight manual DI container and Coil 3 TV-calibrated ImageLoader factory.
 * Zero Hilt/Kapt codegen overhead for faster cold starts on modest Android TV boxes.
 */
class KinoApplication : Application(), SingletonImageLoader.Factory {

    lateinit var sessionStore: SessionStore
        private set
    lateinit var apiClient: JellyfinApiClient
        private set
    lateinit var udpDiscovery: UdpServerDiscovery
        private set
    lateinit var mediaRepository: MediaRepository
        private set
    lateinit var musicController: MusicPlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        sessionStore = SessionStore(applicationContext)
        val deviceId = runBlocking { sessionStore.getOrCreateDeviceId() }
        val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android TV" }

        apiClient = JellyfinApiClient(
            deviceName = deviceName,
            deviceId = deviceId,
            appVersion = BuildConfig.VERSION_NAME
        )
        udpDiscovery = UdpServerDiscovery()
        mediaRepository = MediaRepository(apiClient = apiClient)
        musicController = MusicPlayerController(applicationContext, mediaRepository)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { JellyfinApiClient.defaultHttpClient() }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.18)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("kino_image_cache").toOkioPath())
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .crossfade(180)
            .build()
    }
}
