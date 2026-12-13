package com.shadowhub.studio.di

import android.content.Context
import com.shadowhub.studio.data.local.CustomAppDao
import com.shadowhub.studio.data.local.NetworkConfigDao
import com.shadowhub.studio.data.local.SecurityConfigDao
import com.shadowhub.studio.data.local.ShadowDatabase
import com.shadowhub.studio.security.EncryptedPreferenceManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideShadowDatabase(
        @ApplicationContext context: Context
    ): ShadowDatabase = ShadowDatabase.getDatabase(context)

    @Provides
    @Singleton
    fun provideSecurityConfigDao(database: ShadowDatabase): SecurityConfigDao =
        database.securityConfigDao()

    @Provides
    @Singleton
    fun provideNetworkConfigDao(database: ShadowDatabase): NetworkConfigDao =
        database.networkConfigDao()

    @Provides
    @Singleton
    fun provideCustomAppDao(database: ShadowDatabase): CustomAppDao =
        database.customAppDao()

    @Provides
    @Singleton
    fun provideEncryptedPreferenceManager(
        @ApplicationContext context: Context
    ): EncryptedPreferenceManager = EncryptedPreferenceManager(context)
}
