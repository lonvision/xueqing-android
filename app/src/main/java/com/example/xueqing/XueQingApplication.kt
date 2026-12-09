package com.example.xueqing

import android.app.Application
import com.example.xueqing.data.AppDatabase
import com.example.xueqing.data.KeyStoreManager
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.ProviderStore
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ImageStore

/**
 * 学情助手 Application 入口，负责初始化加密存储、配置、本地图片仓库、数据库与后台批改队列。
 */
class XueQingApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    override fun onCreate() {
        super.onCreate()
        KeyStoreManager.init(this)
        AppConfig.init(this)
        ProviderStore.init(this)
        ImageStore.init(this)
        AnalysisCoordinator.init(database.dao())
        AnalysisCoordinator.resetInterrupted()
    }
}
