package com.noxvision.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraIpValidationTest {

    @Test
    fun acceptsPrivateAddresses() {
        listOf(
            "192.168.42.1", // Guide camera default
            "192.168.0.10",
            "10.0.0.1",
            "10.255.255.254",
            "172.16.0.1",
            "172.31.255.1"
        ).forEach { assertTrue("expected valid: $it", CameraSettings.isValidIp(it)) }
    }

    @Test
    fun rejectsPublicAddresses() {
        listOf(
            "8.8.8.8",
            "172.15.0.1",
            "172.32.0.1",
            "192.169.1.1",
            "11.0.0.1",
            "127.0.0.1",
            "0.0.0.0"
        ).forEach { assertFalse("expected invalid: $it", CameraSettings.isValidIp(it)) }
    }

    @Test
    fun rejectsMalformedInput() {
        listOf(
            "",
            "192.168.42",
            "192.168.42.256",
            "192.168.42.1:80",
            "192.168.42.1/evil",
            "camera.local",
            " 192.168.42.1"
        ).forEach { assertFalse("expected invalid: '$it'", CameraSettings.isValidIp(it)) }
    }
}
