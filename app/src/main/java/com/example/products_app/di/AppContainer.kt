package com.example.products_app.di

import android.app.Application
import com.example.di_starterapplication.data.repository.ProductsRepositoryImpl
import com.example.products_app.data.local.ProductsDao
import com.example.products_app.data.local.ProductsDataBase
import com.example.products_app.data.local.ProductsLocalDataSource
import com.example.products_app.data.remote.ProductService
import com.example.products_app.data.remote.ProductsRemoteDataSourceImpl
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class AppContainer (private val application: Application){
    private val BASE_URL = "https://dummyjson.com/"

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
    private val productService:ProductService by lazy {
        retrofit.create(ProductService::class.java)
    }
    private val productDao:ProductsDao by lazy {
        ProductsDataBase.getInstance(application).getProductsDao()
    }
    private val localDataSource by lazy{
        ProductsLocalDataSource(productDao)
    }
    private val remoteDataSource by lazy {
        ProductsRemoteDataSourceImpl(productService)
    }
    val repository by lazy {
        ProductsRepositoryImpl(remoteDataSource, localDataSource)
    }
}