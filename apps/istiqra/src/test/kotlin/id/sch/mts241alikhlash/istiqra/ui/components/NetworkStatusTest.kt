package id.sch.mts241alikhlash.istiqra.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkStatusTest {
    @Test
    fun `a validated wifi network with internet is wifi`() {
        assertEquals(NetworkStatus.WIFI, networkStatusOf(hasInternet = true, validated = true, wifi = true, cellular = false))
    }

    @Test
    fun `a validated cellular network with internet is cellular`() {
        assertEquals(NetworkStatus.CELLULAR, networkStatusOf(hasInternet = true, validated = true, wifi = false, cellular = true))
    }

    @Test
    fun `a validated network on another transport is other`() {
        assertEquals(NetworkStatus.OTHER, networkStatusOf(hasInternet = true, validated = true, wifi = false, cellular = false))
    }

    @Test
    fun `an unvalidated network is offline even with internet and wifi`() {
        assertEquals(NetworkStatus.OFFLINE, networkStatusOf(hasInternet = true, validated = false, wifi = true, cellular = false))
    }

    @Test
    fun `a network without the internet capability is offline`() {
        assertEquals(NetworkStatus.OFFLINE, networkStatusOf(hasInternet = false, validated = true, wifi = true, cellular = false))
    }

    @Test
    fun `no network at all is offline`() {
        assertEquals(NetworkStatus.OFFLINE, networkStatusOf(hasInternet = false, validated = false, wifi = false, cellular = false))
    }
}
