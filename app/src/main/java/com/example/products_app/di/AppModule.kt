package com.example.products_app.di

import android.app.Application
import androidx.room.Room
import com.example.products_app.data.local.ProductsDataBase
import com.example.products_app.data.remote.ProductService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule{ //<-- singletone
    private val BASE_URL = "https://dummyjson.com/"
    @Provides
    @Singleton
    fun providerRetrofit():Retrofit{
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
    @Provides
    fun provideProductService(retrofit: Retrofit):ProductService{
        return retrofit.create(ProductService::class.java)
    }
    @Provides
    @Singleton
    fun provideProductDataBase(application: Application):ProductsDataBase{
        return Room.databaseBuilder(application, ProductsDataBase::class.java, "roomdb").build()
    }
    @Provides
    fun provideProductDao(db:ProductsDataBase)=db.getProductsDao()
}