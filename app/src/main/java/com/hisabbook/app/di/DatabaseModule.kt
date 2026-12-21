package com.hisabbook.app.di

import android.content.Context
import com.hisabbook.app.data.db.HisabDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    // ShopDao and AppSettingsDao are @Inject-constructed singletons, so only the database is provided here.
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): HisabDatabase = HisabDatabase(context)
}
