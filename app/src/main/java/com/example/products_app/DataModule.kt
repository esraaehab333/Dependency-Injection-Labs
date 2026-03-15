package com.example.products_app

import androidx.room.Room
import com.example.di_starterapplication.data.repository.ProductsRepository
import com.example.di_starterapplication.data.repository.ProductsRepositoryImpl
import com.example.products_app.all.AllProductsViewModel
import com.example.products_app.data.local.ProductsDataBase
import com.example.products_app.data.local.ProductsLocalDataSource
import com.example.products_app.data.remote.ProductService
import com.example.products_app.data.remote.ProductsRemoteDataSourceImpl
import com.example.products_app.fav.FavProductsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private const val BASE_URL = "https://dummyjson.com/"

val dataModule = module {

    single<Retrofit> {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    single<ProductsDataBase> {
        Room.databaseBuilder(
            androidContext(),
            ProductsDataBase::class.java,
            "roomdb"
        ).build()
    }

    single { get<Retrofit>().create(ProductService::class.java) }
    single { get<ProductsDataBase>().getProductsDao() }

    factory { ProductsRemoteDataSourceImpl(get()) }

    factory { ProductsLocalDataSource(get()) }

    single<ProductsRepository> {
        ProductsRepositoryImpl(
            remoteDataSource = get<ProductsRemoteDataSourceImpl>(),
            localDataSource = get<ProductsLocalDataSource>()
        )
    }

    viewModel { AllProductsViewModel(get()) }
    viewModel { FavProductsViewModel(get()) }
}