package com.example.products_app.all

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Scaffold
import androidx.lifecycle.ViewModelProvider
import com.example.di_starterapplication.data.repository.ProductsRepositoryImpl
import com.example.products_app.ProductApp
import com.example.products_app.data.local.ProductsDataBase
import com.example.products_app.data.local.ProductsLocalDataSource
import com.example.products_app.data.model.Product
import com.example.products_app.data.remote.ProductsRemoteDataSourceImpl
import com.example.products_app.servicelocator.ServiceLocator

class AllProductsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val service:ServiceLocator = (application as ProductApp).serviceLocator
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel = ViewModelProvider(this, AllProductFactory(
                ProductsRepositoryImpl.getInstance(service)
            ))[AllProductsViewModel::class.java]
            AllProductsScreen(viewModel)
        }
    }
}
