package com.example.products_app.servicelocator

import android.app.Application
import android.net.Network
import com.example.di_starterapplication.data.repository.ProductsRepository
import com.example.di_starterapplication.data.repository.ProductsRepositoryImpl
import com.example.products_app.data.local.LocalDataSource
import com.example.products_app.data.local.ProductsDao
import com.example.products_app.data.local.ProductsDataBase
import com.example.products_app.data.local.ProductsLocalDataSource
import com.example.products_app.data.remote.ProductResponse
import com.example.products_app.data.remote.ProductService
import com.example.products_app.data.remote.ProductsRemoteDataSourceImpl
import com.example.products_app.data.remote.RemoteDataSource
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// any dependancy in application like the room and retrofit
// in the dao and the network service
class ServiceLocator (private val application: Application){
    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl("https://dummyjson.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    fun provideProductsDao():ProductsDao{
        return ProductsDataBase.getInstance(application).getProductsDao()
    }
    fun provideProductsService():ProductService{
        return retrofit.create(ProductService::class.java)
    }
    fun provideProductLocalDataSource(): LocalDataSource = ProductsLocalDataSource( service = this)
    fun provideProductRemoteDataSource(): RemoteDataSource = ProductsRemoteDataSourceImpl(service = this)
    fun provideProductRepository(): ProductsRepository = ProductsRepositoryImpl(serviceLocator = this)
}