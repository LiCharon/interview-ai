package com.interviewai.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewai.common.GlobalExceptionHandler;
import com.interviewai.interceptor.JwtInterceptor;
import com.interviewai.utils.JwtUtil;
import com.interviewai.utils.VolcengineAsrClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VoiceControllerTest {

    private final VolcengineAsrClient asr = mock(VolcengineAsrClient.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        GlobalExceptionHandler advice = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(advice, "objectMapper", new ObjectMapper());
        JwtInterceptor jwt = new JwtInterceptor();
        ReflectionTestUtils.setField(jwt, "jwtUtil", mock(JwtUtil.class));
        mvc = MockMvcBuilders.standaloneSetup(new VoiceController(asr))
                .setControllerAdvice(advice)
                .addInterceptors(jwt)
                .build();
    }

    @Test
    void requiresLoginBeforeReadingAudioOrSettings() throws Exception {
        mvc.perform(post("/api/voice/transcribe").contentType("audio/wav").content(createWav(8000)))
                .andExpect(jsonPath("$.code").value(401));
        mvc.perform(get("/api/voice/status")).andExpect(jsonPath("$.code").value(401));
        verifyNoInteractions(asr);
    }

    @Test
    void disabledServiceReportsAvailabilityAndRejectsAudio() throws Exception {
        mvc.perform(get("/api/voice/status").header("Authorization", "Bearer test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configured").value(false))
                .andExpect(jsonPath("$.data.maxSeconds").value(90));

        mvc.perform(post("/api/voice/transcribe").header("Authorization", "Bearer test-token")
                        .contentType("audio/wav").content(createWav(8000)))
                .andExpect(jsonPath("$.message").value("语音识别未配置，可以继续文字作答"));
        verify(asr, never()).transcribe(any());
    }

    @Test
    void returnsDurationFromAudioSamplesAndEditableText() throws Exception {
        byte[] wav = createWav(8000);
        when(asr.isConfigured()).thenReturn(true);
        when(asr.transcribe(aryEq(wav))).thenReturn("转写稿");

        mvc.perform(post("/api/voice/transcribe").header("Authorization", "Bearer test-token")
                        .contentType("audio/wav").content(wav))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.text").value("转写稿"))
                .andExpect(jsonPath("$.data.durationMs").value(500));
    }

    @Test
    void rejectsEmptyOversizedAndUnsupportedAudioBeforeSending() throws Exception {
        when(asr.isConfigured()).thenReturn(true);
        mvc.perform(post("/api/voice/transcribe").header("Authorization", "Bearer test-token")
                        .contentType("audio/wav").content(createWav(0)))
                .andExpect(jsonPath("$.code").value(400));
        mvc.perform(post("/api/voice/transcribe").header("Authorization", "Bearer test-token")
                        .contentType("audio/wav").content(new byte[200]))
                .andExpect(jsonPath("$.code").value(400));
        mvc.perform(post("/api/voice/transcribe").header("Authorization", "Bearer test-token")
                        .contentType("audio/wav").content(createWav(90 * 16000 + 1)))
                .andExpect(jsonPath("$.code").value(400));
        mvc.perform(post("/api/voice/transcribe").header("Authorization", "Bearer test-token")
                        .contentType("audio/mp3").content(new byte[100]))
                .andExpect(jsonPath("$.code").value(400));
        verify(asr, never()).transcribe(any());
    }

    private byte[] createWav(int samples) {
        int dataSize = samples * 2;
        ByteBuffer wav = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + dataSize);
        wav.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16);
        wav.putShort((short) 1).putShort((short) 1).putInt(16000).putInt(32000);
        wav.putShort((short) 2).putShort((short) 16);
        wav.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(dataSize);
        return wav.array();
    }
}
