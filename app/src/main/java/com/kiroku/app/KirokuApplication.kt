package com.kiroku.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.kiroku.app.core.network.createImageHttpClient

class KirokuApplication :
    Application(),
    SingletonImageLoader.Factory {
    val appContainer: DefaultAppContainer by lazy { DefaultAppContainer(this) }

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader
        .Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { createImageHttpClient() })) }
        .build()
}
