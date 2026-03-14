package com.example.products_app.data.remote

import com.example.products_app.data.model.Product
import com.example.products_app.servicelocator.ServiceLocator

class ProductsRemoteDataSourceImpl(private val service: ServiceLocator) : RemoteDataSource {
    override suspend fun getAllProducts(): List<Product>?{
        try {
            return service.provideProductsService().getAllProducts().body()?.products
        }catch (th: Throwable){
            throw th
        }
    }
}