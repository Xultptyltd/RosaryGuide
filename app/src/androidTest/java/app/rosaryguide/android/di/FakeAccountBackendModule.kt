package app.rosaryguide.android.di

import app.rosaryguide.core.data.auth.AuthBackend
import app.rosaryguide.core.data.sync.AccountRemote
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [AccountBackendModule::class],
)
object FakeAccountBackendModule {
    @Provides
    @Singleton
    fun provideAuthBackend(): AuthBackend = FakeAuthBackend()

    @Provides
    @Singleton
    fun provideAccountRemote(): AccountRemote = FakeAccountRemote()
}
