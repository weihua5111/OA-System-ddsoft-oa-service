package org.flowengine.application.im.service.impl;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("dev")
@Tag("local")
class ImVoiceContentProtocolTest {

    @Test
    void looksLikeDurationOnlyAcceptsSeconds() {
        assertTrue(ImMessageApplicationServiceImpl.looksLikeDurationOnly("3"));
        assertTrue(ImMessageApplicationServiceImpl.looksLikeDurationOnly("12.5"));
        assertTrue(ImMessageApplicationServiceImpl.looksLikeDurationOnly(" 60 "));
    }

    @Test
    void looksLikeDurationOnlyRejectsUrls() {
        assertFalse(ImMessageApplicationServiceImpl.looksLikeDurationOnly("/im/2026-09/a.webm"));
        assertFalse(ImMessageApplicationServiceImpl.looksLikeDurationOnly("img[xxx]"));
        assertFalse(ImMessageApplicationServiceImpl.looksLikeDurationOnly(""));
        assertFalse(ImMessageApplicationServiceImpl.looksLikeDurationOnly(null));
        assertFalse(ImMessageApplicationServiceImpl.looksLikeDurationOnly("12345"));
    }
}
