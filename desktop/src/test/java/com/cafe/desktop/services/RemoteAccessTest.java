package com.cafe.desktop.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RemoteAccessTest {

    @Test
    void readsPublicUrlOfConnectedNode() {
        assertEquals("https://cafe.tail123.ts.net", RemoteAccess.publicUrl(
                "{\"BackendState\":\"Running\",\"Self\":{\"DNSName\":\"cafe.tail123.ts.net.\"}}"));
    }

    @Test
    void noUrlWhenNotLoggedInOrUnavailable() {
        assertNull(RemoteAccess.publicUrl("{\"BackendState\":\"NeedsLogin\",\"Self\":{\"DNSName\":\"\"}}"));
        assertNull(RemoteAccess.publicUrl(""));
    }
}
