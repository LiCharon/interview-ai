package com.interviewai.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewai.common.BusinessException;
import com.interviewai.interceptor.RateLimitInterceptor;
import com.interviewai.utils.JwtUtil;
import com.interviewai.utils.VolcengineStreamingAsrClient;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

import javax.servlet.ServletContext;
import javax.websocket.CloseReason;
import javax.websocket.DeploymentException;
import javax.websocket.Endpoint;
import javax.websocket.EndpointConfig;
import javax.websocket.Session;
import javax.websocket.server.ServerContainer;
import javax.websocket.server.ServerEndpointConfig;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class VoiceStreamEndpoint implements SmartInitializingSingleton {
    private static final int MAX_PCM_BYTES = 16000 * 2 * 90;

    private final ServletContext servletContext;
    private final JwtUtil jwt;
    private final ObjectMapper json;
    private final RateLimitInterceptor rateLimiter;
    private final VolcengineStreamingAsrClient asr;
    private final Set<Long> activeUsers = ConcurrentHashMap.newKeySet();
    private final Semaphore capacity = new Semaphore(24);

    @Override
    public void afterSingletonsInstantiated() {
        ServerContainer webSockets = (ServerContainer) servletContext.getAttribute(ServerContainer.class.getName());
        if (webSockets == null) throw new IllegalStateException("WebSocket container is unavailable");
        ServerEndpointConfig config = ServerEndpointConfig.Builder.create(Connection.class, "/api/voice/stream")
                .configurator(new ServerEndpointConfig.Configurator() {
                    @Override
                    public <T> T getEndpointInstance(Class<T> type) {
                        return type.cast(new Connection(VoiceStreamEndpoint.this));
                    }
                }).build();
        try {
            webSockets.addEndpoint(config);
        } catch (DeploymentException failure) {
            throw new IllegalStateException("Cannot register the voice stream", failure);
        }
    }

    public static final class Connection extends Endpoint {
        private final VoiceStreamEndpoint owner;
        private Session browser;
        private Long userId;
        private VolcengineStreamingAsrClient.Session upstream;
        private boolean finishing;
        private boolean closed;
        private int audioBytes;
        private String transcript = "";

        private Connection(VoiceStreamEndpoint owner) {
            this.owner = owner;
        }

        @Override
        public void onOpen(Session browser, EndpointConfig configuration) {
            this.browser = browser;
            browser.setMaxIdleTimeout(8000);
            browser.getUserProperties().put("org.apache.tomcat.websocket.BLOCKING_SEND_TIMEOUT", 3000L);
            browser.setMaxBinaryMessageBufferSize(6400);
            browser.setMaxTextMessageBufferSize(4096);
            browser.addMessageHandler(String.class, this::control);
            browser.addMessageHandler(byte[].class, this::audio);
        }

        private synchronized void control(String message) {
            if (closed) return;
            JsonNode command;
            try {
                command = owner.json.readTree(message);
            } catch (IOException failure) {
                fail("语音请求格式错误。");
                return;
            }
            if (command == null) {
                fail("语音请求为空。");
                return;
            }
            switch (command.path("type").asText()) {
                case "auth":
                    if (userId != null) {
                        fail("语音连接已验证。");
                        return;
                    }
                    connect(command.path("token").asText());
                    break;
                case "finish":
                    finish();
                    break;
                default:
                    fail("无法识别语音请求。");
            }
        }

        private void connect(String token) {
            Long authenticatedUser;
            try {
                owner.jwt.validateToken(token);
                authenticatedUser = owner.jwt.getUserId(token);
                if (authenticatedUser == null) throw new IllegalArgumentException("Missing user ID");
            } catch (BusinessException | IllegalArgumentException failure) {
                send(Map.of("type", "error", "message", "登录已过期，请重新登录。", "unauthorized", true));
                closeBrowser();
                return;
            }
            if (!owner.asr.isConfigured()) {
                fail("语音识别未配置，可以继续打字。");
                return;
            }
            if (!owner.activeUsers.add(authenticatedUser)) {
                fail("你已有一段录音在处理，请结束后重试。");
                return;
            }
            if (!owner.capacity.tryAcquire()) {
                owner.activeUsers.remove(authenticatedUser);
                fail("语音服务繁忙，可以稍后再试或继续打字。");
                return;
            }
            userId = authenticatedUser;
            try {
                owner.rateLimiter.checkUserRateLimit("voice_transcribe", authenticatedUser, 12, 1,
                        TimeUnit.MINUTES, "语音作答过于频繁，请稍后再试或继续打字。");
            } catch (BusinessException failure) {
                fail(failure.getMessage());
                return;
            }
            browser.setMaxIdleTimeout(15_000);
            owner.asr.open(this::recognize, this::complete, this::fail).thenAccept(this::connected);
        }

        private synchronized void connected(VolcengineStreamingAsrClient.Session session) {
            if (closed) {
                session.close();
                return;
            }
            upstream = session;
            send(Map.of("type", "ready"));
        }

        private synchronized void audio(byte[] pcm) {
            if (closed) return;
            if (upstream == null || finishing || pcm.length == 0 || pcm.length % 2 != 0
                    || pcm.length > MAX_PCM_BYTES - audioBytes) {
                fail("录音无效或已达到 90 秒，可以继续打字。");
                return;
            }
            audioBytes += pcm.length;
            try {
                upstream.send(pcm);
            } catch (IOException failure) {
                fail("无法发送录音，可以继续打字。");
            }
        }

        private void finish() {
            if (upstream == null || audioBytes == 0) {
                fail("未收到录音，请重试或继续打字。");
            } else if (!finishing) {
                finishing = true;
                try {
                    upstream.finish();
                } catch (IOException failure) {
                    fail("无法完成语音转写，可以继续打字。");
                }
            }
        }

        private synchronized void recognize(String text) {
            if (closed || text.equals(transcript)) return;
            transcript = text;
            send(Map.of("type", "partial", "text", text));
        }

        private synchronized void complete() {
            if (closed) return;
            if (transcript.isBlank()) {
                fail("这段录音未识别到文字，请重录或继续打字。");
                return;
            }
            send(Map.of("type", "final", "text", transcript, "durationMs", audioBytes / 32L));
            closeBrowser();
        }

        private synchronized void fail(String message) {
            if (closed) return;
            send(Map.of("type", "error", "message", message));
            closeBrowser();
        }

        private void send(Map<String, ?> payload) {
            try {
                if (browser.isOpen()) browser.getBasicRemote().sendText(owner.json.writeValueAsString(payload));
            } catch (IOException | IllegalStateException failure) {
                closeBrowser();
            }
        }

        private void closeBrowser() {
            release();
            try {
                if (browser.isOpen()) browser.close();
            } catch (IOException ignored) {
                // The peer may already have disconnected.
            }
        }

        private synchronized void release() {
            if (closed) return;
            closed = true;
            if (upstream != null) upstream.close();
            if (userId != null) {
                owner.activeUsers.remove(userId);
                owner.capacity.release();
            }
        }

        @Override
        public void onClose(Session session, CloseReason reason) {
            release();
        }

        @Override
        public synchronized void onError(Session session, Throwable failure) {
            closeBrowser();
        }
    }
}
