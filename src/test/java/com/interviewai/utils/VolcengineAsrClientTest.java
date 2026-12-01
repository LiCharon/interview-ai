package com.interviewai.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class VolcengineAsrClientTest {

    private static final String ENDPOINT = "https://openspeech.bytedance.com/api/v3/auc/bigmodel/recognize/flash";
    private final RestTemplate http = new RestTemplate();
    private final VolcengineAsrClient client = new VolcengineAsrClient(" test-key ", new ObjectMapper(), http);
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        server = MockRestServiceServer.bindTo(http).build();
    }

    @Test
    void blankKeyLeavesTranscriptionDisabled() {
        VolcengineAsrClient disabled = new VolcengineAsrClient("  ", new ObjectMapper(), http);
        assertFalse(disabled.isConfigured());
        BusinessException failure = assertThrows(BusinessException.class, () -> disabled.transcribe(new byte[1]));
        assertTrue(failure.getMessage().contains("未配置"));
        server.verify();
    }

    @Test
    void sendsDirectAudioAndReturnsEditableText() {
        byte[] audio = {1, 2, 3, 4};
        server.expect(requestTo(ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Api-Key", "test-key"))
                .andExpect(header("X-Api-Resource-Id", "volc.bigasr.auc_turbo"))
                .andExpect(header("X-Api-Sequence", "-1"))
                .andExpect(request -> assertDoesNotThrow(() -> UUID.fromString(request.getHeaders().getFirst("X-Api-Request-Id"))))
                .andExpect(jsonPath("$.audio.data").value(Base64.getEncoder().encodeToString(audio)))
                .andExpect(jsonPath("$.audio.url").doesNotExist())
                .andExpect(jsonPath("$.audio.format").value("wav"))
                .andExpect(jsonPath("$.request.model_name").value("bigmodel"))
                .andRespond(withSuccess("{\"result\":{\"text\":\"  我使用 Spring MVC。  \"}}", MediaType.APPLICATION_JSON)
                        .headers(providerStatus("20000000")));

        assertTrue(client.isConfigured());
        assertEquals("我使用 Spring MVC。", client.transcribe(audio));
        server.verify();
    }

    @Test
    void upstreamApplicationErrorUsesSafeMessage() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess("{\"error\":\"private detail\"}", MediaType.APPLICATION_JSON)
                        .headers(providerStatus("45000000")));

        BusinessException failure = assertThrows(BusinessException.class, () -> client.transcribe(new byte[1]));
        assertEquals(ResultCode.AI_ERROR.getCode(), failure.getCode());
        assertFalse(failure.getMessage().contains("private detail"));
        server.verify();
    }

    @Test
    void blankSpeechAllowsRetryOrTyping() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess("{\"result\":{\"text\":\" \"}}", MediaType.APPLICATION_JSON)
                        .headers(providerStatus("20000000")));

        BusinessException failure = assertThrows(BusinessException.class, () -> client.transcribe(new byte[1]));
        assertTrue(failure.getMessage().contains("未识别"));
        server.verify();
    }

    @Test
    void invalidSuccessResponseDoesNotBecomeAnswer() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess("{\"result\":{\"text\":23}}", MediaType.APPLICATION_JSON)
                        .headers(providerStatus("20000000")));

        BusinessException failure = assertThrows(BusinessException.class, () -> client.transcribe(new byte[1]));
        assertEquals(ResultCode.AI_RESPONSE_FORMAT_ERROR.getCode(), failure.getCode());
        server.verify();
    }

    @Test
    void rejectedProviderKeyDoesNotInvalidateInterviewLogin() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("provider response"));

        BusinessException failure = assertThrows(BusinessException.class, () -> client.transcribe(new byte[1]));
        assertEquals(ResultCode.AI_ERROR.getCode(), failure.getCode());
        assertFalse(failure.getMessage().contains("provider response"));
        server.verify();
    }

    @Test
    void timeoutAllowsRetryOrTyping() {
        server.expect(requestTo(ENDPOINT)).andRespond(withException(new SocketTimeoutException()));

        BusinessException failure = assertThrows(BusinessException.class, () -> client.transcribe(new byte[1]));
        assertEquals(ResultCode.AI_TIMEOUT.getCode(), failure.getCode());
        server.verify();
    }

    private HttpHeaders providerStatus(String status) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Api-Status-Code", status);
        return headers;
    }
}
