package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalNetworkEndpointTest {
    @Test
    fun classifiesTailscaleAndPrivateLanAddresses() {
        assertEquals(
            "remote",
            JournalLocalServer.classifyEndpoint(
                "100.64.0.10",
                "tun0",
            ),
        )
        assertEquals(
            "remote",
            JournalLocalServer.classifyEndpoint(
                "100.101.2.3",
                "rmnet0",
            ),
        )
        assertEquals(
            "lan",
            JournalLocalServer.classifyEndpoint(
                "192.168.1.20",
                "wlan0",
            ),
        )
        assertEquals(
            "lan",
            JournalLocalServer.classifyEndpoint(
                "10.0.0.12",
                "wlan0",
            ),
        )
    }

    @Test
    fun pairingEndpointKeepsKindAndMcpUrl() {
        val endpoint = JournalNetworkEndpoint(
            address = "100.64.0.10",
            interfaceName = "tun0",
            kind = "remote",
            label = "Remote VPN",
            url = "http://100.64.0.10:8789/mcp",
        ).toJson()

        assertEquals("remote", endpoint.getString("kind"))
        assertEquals("Remote VPN", endpoint.getString("label"))
        assertEquals(
            "http://100.64.0.10:8789/mcp",
            endpoint.getString("url"),
        )
    }

    @Test
    fun excludesCarrierInterfacesFromReusableEndpoints() {
        assertEquals(
            true,
            JournalLocalServer.isCarrierInterface("rmnet_data0"),
        )
        assertEquals(
            true,
            JournalLocalServer.isCarrierInterface("ccmni1"),
        )
        assertEquals(
            false,
            JournalLocalServer.isCarrierInterface("wlan0"),
        )
        assertEquals(
            false,
            JournalLocalServer.isCarrierInterface("tun0"),
        )
    }

    @Test
    fun parsesPhoneAttachmentDeletePathsConservatively() {
        assertEquals(
            "entry-1" to "attachment-2",
            JournalLocalServer.attachmentDeleteTarget(
                "/v1/journal/entries/entry-1/attachments/attachment-2",
            ),
        )
        assertEquals(
            null,
            JournalLocalServer.attachmentDeleteTarget(
                "/v1/journal/entries/entry-1/flags",
            ),
        )
        assertEquals(
            null,
            JournalLocalServer.attachmentDeleteTarget(
                "/v1/journal/entries/entry-1/attachments/",
            ),
        )
    }
}
