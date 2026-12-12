package com.interviewai.utils;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class VolcengineStreamingAsrClientTest {
    @Test
    void audioFramesUseGzipAndOnlyLastFrameCarriesEndFlag() throws Exception {
        byte[] pcm = {0, 1, 2, 3};
        assertFrame(VolcengineStreamingAsrClient.frame(0x20, 0x01, pcm), 0x20, 0x01, pcm);
        assertFrame(VolcengineStreamingAsrClient.frame(0x22, 0x01, pcm), 0x22, 0x01, pcm);
    }

    @Test
    void initialFrameUsesJsonSerializationAndGzip() throws Exception {
        byte[] json = "{\"audio\":{\"format\":\"pcm\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertFrame(VolcengineStreamingAsrClient.frame(0x10, 0x11, json), 0x10, 0x11, json);
    }

    private void assertFrame(ByteBuffer frame, int typeAndFlags, int serializationAndCompression, byte[] original)
            throws Exception {
        assertEquals(0x11, Byte.toUnsignedInt(frame.get()));
        assertEquals(typeAndFlags, Byte.toUnsignedInt(frame.get()));
        assertEquals(serializationAndCompression, Byte.toUnsignedInt(frame.get()));
        assertEquals(0, frame.get());
        assertEquals(frame.remaining() - 4, frame.getInt());
        byte[] compressed = new byte[frame.remaining()];
        frame.get(compressed);
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
            assertArrayEquals(original, gzip.readAllBytes());
        }
    }
}
