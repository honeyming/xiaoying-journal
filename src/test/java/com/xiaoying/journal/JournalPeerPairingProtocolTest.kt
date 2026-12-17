package com.xiaoying.journal

import java.io.File
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalPeerPairingProtocolTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun offerProducesOneTimeSixDigitCode() {
        val offer = JournalPeerPairingProtocol.createOffer(
            identity = softwareIdentity("phone-a"),
            endpoint = "192.168.1.20:43123",
            displayName = "Test Phone",
            nowUtc = NOW,
            expiresAtUtc = EXPIRES,
        )

        assertTrue(offer.code.matches(Regex("""\d{6}""")))
        assertEquals(
            offer.code,
            JournalPeerPairingProtocol.codeForOffer(offer.token),
        )
    }

    @Test
    fun tamperedOfferIsRejected() {
        val offer = JournalPeerPairingProtocol.createOffer(
            identity = softwareIdentity("phone-a"),
            endpoint = "192.168.1.20:43123",
            displayName = "Test Phone",
            nowUtc = NOW,
            expiresAtUtc = EXPIRES,
        )
        val parsed = JournalPeerPairingProtocol.parseToken(offer.token)
        parsed.put("endpoint", "192.168.1.99:43123")
        val tampered = JournalPeerPairingProtocol.encodeToken(parsed)

        assertFalse(
            JournalPeerPairingProtocol.verifyOffer(tampered, NOW),
        )
    }

    @Test(expected = JournalPeerPairingException::class)
    fun wrongConfirmationCodeCannotCreateTrust() {
        val offer = JournalPeerPairingProtocol.createOffer(
            identity = softwareIdentity("phone-a"),
            endpoint = "192.168.1.20:43123",
            displayName = "Test Phone",
            nowUtc = NOW,
            expiresAtUtc = EXPIRES,
        )
        val wrong = if (offer.code == "000000") "000001" else "000000"

        JournalPeerPairingProtocol.acceptOffer(
            offerToken = offer.token,
            enteredCode = wrong,
            identity = softwareIdentity("phone-b"),
            displayName = "S24",
            nowUtc = LATER,
        )
    }

    @Test
    fun twoPhonesDeriveTheSameEncryptedSession() {
        val phoneA = softwareIdentity("phone-a")
        val phoneB = softwareIdentity("phone-b")
        val offer = JournalPeerPairingProtocol.createOffer(
            identity = phoneA,
            endpoint = "192.168.1.20:43123",
            displayName = "Test Phone",
            nowUtc = NOW,
            expiresAtUtc = EXPIRES,
        )
        val accepted = JournalPeerPairingProtocol.acceptOffer(
            offerToken = offer.token,
            enteredCode = offer.code,
            identity = phoneB,
            displayName = "S24",
            nowUtc = LATER,
        )
        val completed = JournalPeerPairingProtocol.completeOffer(
            offerState = offer.state,
            acceptanceToken = accepted.token,
            nowUtc = "2026-12-05T10:01:30Z",
        )

        assertArrayEquals(accepted.sessionKey, completed.sessionKey)
        assertEquals("phone-a", accepted.peer.deviceId)
        assertEquals("phone-b", completed.peer.deviceId)
        assertTrue(
            JournalPeerPairingProtocol.verifyAcknowledgement(
                accepted = accepted,
                acknowledgementToken = completed.acknowledgementToken,
                nowUtc = "2026-12-05T10:01:31Z",
            ),
        )
    }

    @Test(expected = JournalPeerPairingException::class)
    fun tamperedAcceptanceProofIsRejected() {
        val offer = JournalPeerPairingProtocol.createOffer(
            identity = softwareIdentity("phone-a"),
            endpoint = "192.168.1.20:43123",
            displayName = "Test Phone",
            nowUtc = NOW,
            expiresAtUtc = EXPIRES,
        )
        val accepted = JournalPeerPairingProtocol.acceptOffer(
            offer.token,
            offer.code,
            softwareIdentity("phone-b"),
            "S24",
            LATER,
        )
        val parsed = JournalPeerPairingProtocol.parseToken(accepted.token)
        parsed.put("code_proof", "invalid")
        val tampered = JournalPeerPairingProtocol.encodeToken(parsed)

        JournalPeerPairingProtocol.completeOffer(
            offer.state,
            tampered,
            "2026-12-05T10:01:30Z",
        )
    }

    @Test
    fun expiredOffersCannotBeAccepted() {
        val offer = JournalPeerPairingProtocol.createOffer(
            identity = softwareIdentity("phone-a"),
            endpoint = "192.168.1.20:43123",
            displayName = "Test Phone",
            nowUtc = NOW,
            expiresAtUtc = EXPIRES,
        )
        val failure = runCatching {
            JournalPeerPairingProtocol.acceptOffer(
                offer.token,
                offer.code,
                softwareIdentity("phone-b"),
                "S24",
                "2026-12-05T10:02:01Z",
            )
        }.exceptionOrNull()

        assertTrue(failure is JournalPeerPairingException)
    }

    @Test
    fun trustIsWrittenOnlyAfterVerifiedPairing() {
        val root = File(temporary.root, "journal-peer-sync")
        val store = JournalPeerTrustStore(root) { 1_000L }
        val phoneA = softwareIdentity("phone-a")
        val phoneB = softwareIdentity("phone-b")
        val offer = JournalPeerPairingProtocol.createOffer(
            phoneA,
            "192.168.1.20:43123",
            "Test Phone",
            NOW,
            EXPIRES,
        )
        val accepted = JournalPeerPairingProtocol.acceptOffer(
            offer.token,
            offer.code,
            phoneB,
            "S24",
            LATER,
        )
        val completed = JournalPeerPairingProtocol.completeOffer(
            offer.state,
            accepted.token,
            "2026-12-05T10:01:30Z",
        )
        assertTrue(store.list(phoneA.identity.fingerprint).isEmpty())

        store.trust(
            localIdentity = phoneA.identity,
            peer = completed.peer,
            displayName = "S24",
            nowUtc = "2026-12-05T10:01:31Z",
        )

        val reopened = JournalPeerTrustStore(root)
        val peers = reopened.list(phoneA.identity.fingerprint)
        assertEquals(1, peers.size)
        assertEquals("phone-b", peers.single().deviceId)
    }

    @Test
    fun changedDeviceKeyCannotOverwriteExistingPairing() {
        val root = File(temporary.root, "journal-peer-sync")
        val store = JournalPeerTrustStore(root)
        val local = softwareIdentity("phone-a")
        val first = softwareIdentity("phone-b")
        val replacement = softwareIdentity("phone-b")
        store.trust(
            local.identity,
            first.identity,
            "S24",
            NOW,
        )
        val failure = runCatching {
            store.trust(
                local.identity,
                replacement.identity,
                "S24",
                LATER,
            )
        }.exceptionOrNull()

        assertTrue(failure is JournalPeerPairingException)
        assertEquals(
            first.identity.fingerprint,
            store.list(local.identity.fingerprint).single().fingerprint,
        )
    }

    @Test
    fun unpairedDeviceNeverRunsBackgroundListener() {
        assertFalse(
            JournalPeerNetworkPolicy.canRunBackgroundSync(
                hasTrustedPeer = false,
                appForeground = true,
                autoSyncEnabled = true,
            ),
        )
        assertFalse(
            JournalPeerNetworkPolicy.canRunBackgroundSync(
                hasTrustedPeer = true,
                appForeground = false,
                autoSyncEnabled = true,
            ),
        )
        assertTrue(
            JournalPeerNetworkPolicy.canRunBackgroundSync(
                hasTrustedPeer = true,
                appForeground = true,
                autoSyncEnabled = true,
            ),
        )
        assertTrue(
            JournalPeerNetworkPolicy.canStartPairingListener(
                appForeground = true,
                privacyCoverVisible = false,
            ),
        )
        assertFalse(
            JournalPeerNetworkPolicy.canStartPairingListener(
                appForeground = false,
                privacyCoverVisible = false,
            ),
        )
    }

    @Test
    fun differentOffersProduceDifferentTokens() {
        val phoneA = softwareIdentity("phone-a")
        val first = JournalPeerPairingProtocol.createOffer(
            phoneA,
            "192.168.1.20:43123",
            "Test Phone",
            NOW,
            EXPIRES,
        )
        val second = JournalPeerPairingProtocol.createOffer(
            phoneA,
            "192.168.1.20:43124",
            "Test Phone",
            NOW,
            EXPIRES,
        )

        assertNotEquals(first.token, second.token)
        assertTrue(first.code.matches(Regex("""\d{6}""")))
        assertTrue(second.code.matches(Regex("""\d{6}""")))
    }

    @Test
    fun pairedSessionEncryptsAndAuthenticatesTraffic() {
        val phoneA = softwareIdentity("phone-a")
        val phoneB = softwareIdentity("phone-b")
        val offer = JournalPeerPairingProtocol.createOffer(
            phoneA,
            "192.168.1.20:43123",
            "Test Phone",
            NOW,
            EXPIRES,
        )
        val accepted = JournalPeerPairingProtocol.acceptOffer(
            offer.token,
            offer.code,
            phoneB,
            "S24",
            LATER,
        )
        val completed = JournalPeerPairingProtocol.completeOffer(
            offer.state,
            accepted.token,
            "2026-12-05T10:01:30Z",
        )
        val plaintext = """{"body":"private journal content"}"""
            .toByteArray(Charsets.UTF_8)

        val envelope = JournalPeerSecureChannel.seal(
            completed.sessionKey,
            plaintext,
            "journal-record:entry-1",
        )
        val opened = JournalPeerSecureChannel.open(
            accepted.sessionKey,
            envelope,
            "journal-record:entry-1",
        )
        val tampered = JournalPeerSecureChannel.parseEnvelope(envelope).apply {
            put("ciphertext", "AAAA")
        }
        val tamperResult = runCatching {
            JournalPeerSecureChannel.open(
                accepted.sessionKey,
                tampered.toString(),
                "journal-record:entry-1",
            )
        }.exceptionOrNull()

        assertArrayEquals(plaintext, opened)
        assertTrue(tamperResult is JournalPeerPairingException)
    }

    private fun softwareIdentity(deviceId: String): SoftwareTestIdentity {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        return SoftwareTestIdentity(deviceId, generator.generateKeyPair())
    }

    private class SoftwareTestIdentity(
        deviceId: String,
        private val keyPair: KeyPair,
    ) : JournalPeerIdentitySigner {
        override val identity: JournalPeerPublicIdentity =
            JournalPeerCrypto.identityFromPublicKey(
                deviceId,
                keyPair.public.encoded,
            )

        override fun sign(payload: ByteArray): ByteArray =
            Signature.getInstance("SHA256withECDSA").run {
                initSign(keyPair.private)
                update(payload)
                sign()
            }
    }

    private companion object {
        const val NOW = "2026-12-05T10:00:00Z"
        const val LATER = "2026-12-05T10:01:00Z"
        const val EXPIRES = "2026-12-05T10:02:00Z"
    }
}
