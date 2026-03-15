package com.example.products_app

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class ProductApp :Application(){
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ProductApp)
            modules(dataModule)
        }
    }
}