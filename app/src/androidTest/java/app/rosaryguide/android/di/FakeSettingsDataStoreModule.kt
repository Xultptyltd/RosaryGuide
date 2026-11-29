package app.rosaryguide.android.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.io.File
import javax.inject.Singleton

/**
 * A fresh DataStore file per Hilt test component, so tearing down one test
 * does not leave a live DataStore on the production settings file.
 */
@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [SettingsDataStoreModule::class],
)
object FakeSettingsDataStoreModule {
    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = {
                File(context.cacheDir, "settings-test-${System.nanoTime()}.preferences_pb")
            },
        )
}
