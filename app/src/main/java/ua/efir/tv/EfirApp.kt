package ua.efir.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import ua.efir.tv.data.CrashReporter
import ua.efir.tv.data.Repository
import ua.efir.tv.work.Reminders
import ua.efir.tv.work.ScanWorker

class EfirApp : Application(), ImageLoaderFactory {
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        CrashReporter.install(this)
        repository = Repository(this)
        Reminders.createChannel(this)
        ScanWorker.schedule(this, repository.prefs.settings.value.backgroundCheck)
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(SvgDecoder.Factory()) }
            .crossfade(true)
            // Апаратні bitmap на деяких пристроях показуються як чорні квадрати з шумом.
            .allowHardware(false)
            .build()

    companion object {
        lateinit var instance: EfirApp
            private set
        val repo: Repository get() = instance.repository
    }
}
