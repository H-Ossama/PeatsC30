package io.github.omegadestroyer.pairfree.updates

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReleaseVersionTest {
    @Test fun comparesVersionsAndPrereleases() {
        val beta = ReleaseVersion.parse("0.6.8 Beta")!!
        assertEquals(beta, ReleaseVersion.parse("v0.6.8", prerelease = true))
        assertEquals(beta, ReleaseVersion.parse("v0.6.8-beta"))
        assertTrue(ReleaseVersion.parse("v0.6.8")!! > beta)
        assertTrue(ReleaseVersion.parse("v0.6.9-alpha")!! > beta)
        assertTrue(ReleaseVersion.parse("v0.6.8-beta.2")!! > beta)
        assertTrue(ReleaseVersion.parse("v0.10.0")!! > ReleaseVersion.parse("v0.9.9")!!)
    }

    @Test fun rejectsUnrelatedTags() {
        assertNull(ReleaseVersion.parse("windows-0.6.8"))
        assertNull(ReleaseVersion.parse("nightly"))
    }
}
