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
import id.projectLatihan.skdmaster.data.repo.AttemptRepositoryImpl
import id.projectLatihan.skdmaster.data.repo.QuestionRepositoryImpl
import id.projectLatihan.skdmaster.domain.engine.DefaultQuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.QuestionResolutionService
import id.projectLatihan.skdmaster.domain.engine.StaticQuestionResolver
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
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
    fun provideQuestionResolutionService(
        json: Json,
        staticResolver: StaticQuestionResolver,
    ): QuestionResolutionService = DefaultQuestionResolutionService(
        json = json,
        staticResolver = staticResolver,
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindQuestionRepository(impl: QuestionRepositoryImpl): QuestionRepository

    @Binds
    @Singleton
    abstract fun bindAttemptRepository(impl: AttemptRepositoryImpl): AttemptRepository
}
