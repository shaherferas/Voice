package voice.app.di

import android.app.Application
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.createGraphFactory
import voice.core.common.rootGraph
import voice.core.initializer.AppInitializer
import voice.core.data.repo.BookRepository
import voice.app.LearningSync

class App : Application() {

  @Inject lateinit var appInitializers: Set<AppInitializer>
  @Inject lateinit var bookRepository: BookRepository

  override fun onCreate() {
    super.onCreate()

    rootGraph =
      createGraphFactory<AppGraph.Factory>().create(this).also { graph ->
        graph.inject(this)
      }

    appInitializers.forEach {
      it.onAppStart(this)
    }
    LearningSync.start(this, bookRepository)
  }
}
