package com.quyetbkhoa.qcyrust

import android.app.Application
import com.quyetbkhoa.qcyrust.ble.QcyBleManager
import com.quyetbkhoa.qcyrust.data.PrefsStore

class QcyApp : Application() {
    lateinit var prefs: PrefsStore
        private set
    lateinit var ble: QcyBleManager
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsStore(this)
        ble = QcyBleManager(this, prefs)
    }
}
