package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessoryBatteryPolicyTest {

    @Test
    fun detectsSamsungBluetoothHfpLowBatteryNotification() {
        val match = AccessoryBatteryPolicy.detect(
            packageName = "com.android.bluetooth",
            channelId = "hfp_notification_channel",
            title = "Battery power low",
            text = "10% battery power remaining for Francesco's Buds4 Pro  Bluetooth device"
        )
        assertNotNull(match)
        assertEquals(10, match!!.percent)
        assertEquals("Francesco's Buds4 Pro", match.deviceName)
        assertTrue(match.isLowBattery)
        assertEquals("Buds4 Pro 10%", match.shortText)
    }

    @Test
    fun detectsBudsAndWatchBatteryStatus() {
        val buds = AccessoryBatteryPolicy.detect(
            packageName = "com.samsung.accessory.neobeanmgr",
            channelId = "battery",
            title = "Galaxy Buds3 Pro",
            text = "Left 85% • Right 80% • Case 90% Battery"
        )
        assertNotNull(buds)
        assertEquals(85, buds!!.percent)
        assertEquals("Buds3 Pro 85%", buds.shortText)
    }

    @Test
    fun ignoresWearableFirmwareDownloads() {
        val update = AccessoryBatteryPolicy.detect(
            packageName = "com.samsung.android.app.watchmanager",
            channelId = "update",
            title = "Galaxy Watch7",
            text = "Downloading software update 40%"
        )
        assertNull(update)
    }
}
