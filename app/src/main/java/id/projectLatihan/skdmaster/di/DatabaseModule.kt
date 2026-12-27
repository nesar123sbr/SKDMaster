package id.projectLatihan.skdmaster.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.data.db.SkdMigrations
import id.projectLatihan.skdmaster.data.pack.AssetFactDataProvider
import id.projectLatihan.skdmaster.data.pack.AssetPoolProvider
import id.projectLatihan.skdmaster.data.prefs.UserPreferencesRepositoryImpl
import id.projectLatihan.skdmaster.data.repo.AttemptRepositoryImpl
import id.projectLatihan.skdmaster.data.repo.BookmarkRepositoryImpl
import id.projectLatihan.skdmaster.data.repo.LessonRepositoryImpl
import id.projectLatihan.skdmaster.data.repo.MistakeRepositoryImpl
import id.projectLatihan.skdmaster.data.repo.ProgressBackupRepositoryImpl
import id.projectLatihan.skdmaster.data.repo.QuestionRepositoryImpl
import id.projectLatihan.skdmaster.data.repo.StatsRepositoryImpl
import id.projectLatihan.skdmaster.domain.engine.DefaultQuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.FactDataProvider
import id.projectLatihan.skdmaster.domain.engine.PoolProvider
import id.projectLatihan.skdmaster.domain.engine.QuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.StaticQuestionResolver
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralAnalogyGenerator
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralMatrixGenerator
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralSerialGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.AnalyticalGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.ArithmeticGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.BahasaIndonesiaGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.GeneratorRegistry
import id.projectLatihan.skdmaster.domain.engine.generator.InductiveGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.NumberSeriesGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.QuantCompareGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.SyllogismGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.TwkFactGenerator
import id.projectLatihan.skdmaster.domain.engine.generator.WordProblemGenerator
import id.projectLatihan.skdmaster.domain.engine.template.TemplateEngine
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.BookmarkRepository
import id.projectLatihan.skdmaster.domain.repo.LessonRepository
import id.projectLatihan.skdmaster.domain.repo.MistakeRepository
import id.projectLatihan.skdmaster.domain.repo.ProgressBackupRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import id.projectLatihan.skdmaster.domain.repo.StatsRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSkdDatabase(
        @ApplicationContext context: Context,
    ): SkdDatabase = Room.databaseBuilder(
        context,
        SkdDatabase::class.java,
        SkdDatabase.DB_NAME,
    ).addMigrations(*SkdMigrations.ALL).build()

    @Provides
    @Singleton
    fun provideStaticQuestionResolver(
        randomProvider: RandomProvider,
    ): StaticQuestionResolver = StaticQuestionResolver(randomProvider)

    @Provides
    @Singleton
    fun provideTemplateEngine(
        randomProvider: RandomProvider,
        poolProvider: PoolProvider,
    ): TemplateEngine = TemplateEngine(randomProvider, poolProvider)

    @Provides
    @Singleton
    fun provideGeneratorRegistry(
        randomProvider: RandomProvider,
        poolProvider: PoolProvider,
        factDataProvider: FactDataProvider,
        json: Json,
    ): GeneratorRegistry = GeneratorRegistry(
        listOf(
            ArithmeticGenerator(randomProvider),
            NumberSeriesGenerator(randomProvider),
            QuantCompareGenerator(randomProvider),
            WordProblemGenerator(randomProvider, poolProvider),
            SyllogismGenerator(randomProvider, factDataProvider),
            AnalyticalGenerator(randomProvider, poolProvider, factDataProvider),
            InductiveGenerator(randomProvider, factDataProvider),
            TwkFactGenerator(randomProvider, factDataProvider),
            BahasaIndonesiaGenerator(randomProvider, factDataProvider),
            FiguralSerialGenerator(randomProvider, json),
            FiguralAnalogyGenerator(randomProvider, json),
            FiguralMatrixGenerator(randomProvider, json),
        ),
    )

    @Provides
    @Singleton
    fun provideQuestionResolutionService(
        json: Json,
        staticResolver: StaticQuestionResolver,
        templateEngine: TemplateEngine,
        generatorRegistry: GeneratorRegistry,
    ): QuestionResolutionService = DefaultQuestionResolutionService(
        json = json,
        staticResolver = staticResolver,
        templateEngine = templateEngine,
        generatorRegistry = generatorRegistry,
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindPoolProvider(impl: AssetPoolProvider): PoolProvider

    @Binds
    @Singleton
    abstract fun bindFactDataProvider(impl: AssetFactDataProvider): FactDataProvider

    @Binds
    @Singleton
    abstract fun bindQuestionRepository(impl: QuestionRepositoryImpl): QuestionRepository

    @Binds
    @Singleton
    abstract fun bindAttemptRepository(impl: AttemptRepositoryImpl): AttemptRepository

    @Binds
    @Singleton
    abstract fun bindLessonRepository(impl: LessonRepositoryImpl): LessonRepository

    @Binds
    @Singleton
    abstract fun bindBookmarkRepository(impl: BookmarkRepositoryImpl): BookmarkRepository

    @Binds
    @Singleton
    abstract fun bindStatsRepository(impl: StatsRepositoryImpl): StatsRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(
        impl: UserPreferencesRepositoryImpl,
    ): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindProgressBackupRepository(
        impl: ProgressBackupRepositoryImpl,
    ): ProgressBackupRepository

    @Binds
    @Singleton
    abstract fun bindMistakeRepository(
        impl: MistakeRepositoryImpl,
    ): MistakeRepository
}
