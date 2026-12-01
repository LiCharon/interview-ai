package com.interviewai.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class VolcengineAsrClient {

    private static final String ENDPOINT = "https://openspeech.bytedance.com/api/v3/auc/bigmodel/recognize/flash";
    private static final String RESOURCE_ID = "volc.bigasr.auc_turbo";
    private static final String SUCCESS_STATUS = "20000000";

    private final String apiKey;
    private final ObjectMapper objectMapper;
    private final RestTemplate http;

    @Autowired
    public VolcengineAsrClient(@Value("${voice.volcengine.api-key:${VOLCENGINE_ASR_API_KEY:}}") String apiKey,
                               ObjectMapper objectMapper) {
        this(apiKey, objectMapper, createHttpClient());
    }

    VolcengineAsrClient(String apiKey, ObjectMapper objectMapper, RestTemplate http) {
        this.apiKey = apiKey.trim();
        this.objectMapper = objectMapper;
        this.http = http;
    }

    private static RestTemplate createHttpClient() {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(3000);
        requests.setReadTimeout(25000);
        return new RestTemplate(requests);
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    public String transcribe(byte[] wav) {
        if (!isConfigured()) {
            throw new BusinessException(ResultCode.AI_ERROR, "语音识别未配置，可以继续文字作答");
        }

        String requestId = UUID.randomUUID().toString();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Api-Key", apiKey);
        headers.set("X-Api-Resource-Id", RESOURCE_ID);
        headers.set("X-Api-Request-Id", requestId);
        headers.set("X-Api-Sequence", "-1");
        Map<String, Object> body = Map.of(
                "audio", Map.of("data", Base64.getEncoder().encodeToString(wav), "format", "wav"),
                "request", Map.of("model_name", "bigmodel", "enable_itn", true, "enable_punc", true)
        );

        try {
            byte[] json = objectMapper.writeValueAsBytes(body);
            ResponseEntity<byte[]> response = http.postForEntity(ENDPOINT, new HttpEntity<>(json, headers), byte[].class);
            String status = response.getHeaders().getFirst("X-Api-Status-Code");
            if (!response.getStatusCode().is2xxSuccessful() || !SUCCESS_STATUS.equals(status)) {
                log.warn("语音识别服务拒绝请求，requestId={}，status={}", requestId,
                        status != null && status.matches("[0-9]{8}") ? status : "unknown");
                throw new BusinessException(ResultCode.AI_ERROR, "语音识别服务暂不可用，可以继续文字作答");
            }

            byte[] responseBody = response.getBody();
            JsonNode result = responseBody == null ? null : objectMapper.readTree(responseBody);
            JsonNode text = result == null ? null : result.path("result").path("text");
            if (text == null || !text.isTextual()) {
                throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR, "语音识别结果异常，可以继续文字作答");
            }
            if (text.textValue().isBlank()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "这段录音未识别到文字，请重录或直接输入");
            }
            return text.textValue().strip();
        } catch (ResourceAccessException e) {
            if (e.getMostSpecificCause() instanceof SocketTimeoutException) {
                throw new BusinessException(ResultCode.AI_TIMEOUT, "语音识别超时，可以重录或继续文字作答");
            }
            log.warn("语音识别服务连接失败，requestId={}，type={}", requestId, e.getMostSpecificCause().getClass().getSimpleName());
            throw new BusinessException(ResultCode.AI_ERROR, "语音识别服务暂不可用，可以继续文字作答");
        } catch (HttpStatusCodeException e) {
            log.warn("语音识别服务请求失败，requestId={}，httpStatus={}", requestId, e.getRawStatusCode());
            throw new BusinessException(ResultCode.AI_ERROR, "语音识别服务暂不可用，可以继续文字作答");
        } catch (RestClientException | IOException e) {
            log.warn("语音识别请求失败，requestId={}，type={}", requestId, e.getClass().getSimpleName());
            throw new BusinessException(ResultCode.AI_ERROR, "语音识别服务暂不可用，可以继续文字作答");
        }
    }
}
