package com.example.di_starterapplication.data.repository

import com.example.products_app.data.local.LocalDataSource
import com.example.products_app.data.model.Product
import com.example.products_app.data.remote.RemoteDataSource
import com.example.products_app.servicelocator.ServiceLocator


class ProductsRepositoryImpl(
    private val serviceLocator: ServiceLocator
): ProductsRepository {

    override suspend fun getAllProducts(isOnline: Boolean): List<Product>? {
        return if(isOnline){
            serviceLocator.provideProductRemoteDataSource().getAllProducts()
        }else{
            serviceLocator.provideProductLocalDataSource().getAllProducts()
        }

    }

    override suspend fun addProduct(product: Product): Long {
        return serviceLocator.provideProductLocalDataSource().insertProduct(product)
    }

    override suspend fun removeProduct(product: Product): Int {
        return serviceLocator.provideProductLocalDataSource().deleteProduct(product)
    }

    companion object{
        private var INSTANCE : ProductsRepositoryImpl? = null
        fun getInstance(serviceLocator: ServiceLocator
        ): ProductsRepositoryImpl {
            return INSTANCE ?: synchronized(this){
                val temp = ProductsRepositoryImpl(serviceLocator = serviceLocator)
                INSTANCE = temp
                temp
            }
        }
    }
}