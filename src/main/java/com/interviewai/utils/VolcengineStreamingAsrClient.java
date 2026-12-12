package com.interviewai.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

@Slf4j
@Component
public class VolcengineStreamingAsrClient {
    private static final URI ENDPOINT = URI.create("wss://openspeech.bytedance.com/api/v3/sauc/bigmodel_async");
    private static final String RESOURCE = "volc.seedasr.sauc.duration";
    private static final int MAX_RESPONSE_BYTES = 1_048_576;

    private final String apiKey;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();

    public VolcengineStreamingAsrClient(@Value("${voice.volcengine.api-key:${VOLCENGINE_ASR_API_KEY:}}") String apiKey,
                                         ObjectMapper json) {
        this.apiKey = apiKey.strip();
        this.json = json;
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    public CompletableFuture<Session> open(Consumer<String> transcript, Runnable complete, Consumer<String> error) {
        String requestId = UUID.randomUUID().toString();
        ResponseListener listener = new ResponseListener(transcript, complete, error, requestId);
        return http.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .header("X-Api-Key", apiKey)
                .header("X-Api-Resource-Id", RESOURCE)
                .header("X-Api-Request-Id", requestId)
                .header("X-Api-Connect-Id", requestId)
                .buildAsync(ENDPOINT, listener)
                .thenCompose(socket -> {
                    Session session = new Session(socket, listener);
                    try {
                        byte[] metadata = json.writeValueAsBytes(Map.of(
                                "user", Map.of("uid", requestId),
                                "audio", Map.of("format", "pcm", "codec", "raw", "rate", 16000, "bits", 16, "channel", 1),
                                "request", Map.of("model_name", "bigmodel", "result_type", "full", "enable_itn", true, "enable_punc", true)));
                        return socket.sendBinary(frame(0x10, 0x11, metadata), true).thenApply(ignored -> session)
                                .whenComplete((value, failure) -> { if (failure != null) session.close(); });
                    } catch (IOException failure) {
                        session.close();
                        return CompletableFuture.failedFuture(failure);
                    }
                })
                .whenComplete((session, failure) -> {
                    if (failure == null) return;
                    Throwable cause = failure instanceof CompletionException ? failure.getCause() : failure;
                    if (cause instanceof WebSocketHandshakeException) {
                        int status = ((WebSocketHandshakeException) cause).getResponse().statusCode();
                        log.warn("豆包流式识别连接被拒绝，requestId={}，httpStatus={}", requestId, status);
                        listener.fail(status == 401 || status == 403
                                ? "当前语音 Key 未获流式识别权限，可以继续打字。"
                                : "语音服务暂不可用，可以继续打字。");
                    } else {
                        log.warn("豆包流式识别无法连接，requestId={}，type={}", requestId, cause.getClass().getSimpleName());
                        listener.fail("无法连接语音服务，可以继续打字。");
                    }
                });
    }

    // Package visibility lets the protocol frames be checked without a provider account.
    static ByteBuffer frame(int typeAndFlags, int serializationAndCompression, byte[] content) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer)) {
            gzip.write(content);
        }
        byte[] compressed = buffer.toByteArray();
        return ByteBuffer.allocate(8 + compressed.length)
                .put((byte) 0x11).put((byte) typeAndFlags)
                .put((byte) serializationAndCompression).put((byte) 0)
                .putInt(compressed.length).put(compressed).flip();
    }

    public final class Session {
        private final WebSocket socket;
        private final ResponseListener listener;
        private CompletableFuture<WebSocket> queue;
        private int outstanding;
        private byte[] lastChunk;
        private boolean finished;

        private Session(WebSocket socket, ResponseListener listener) {
            this.socket = socket;
            this.listener = listener;
            this.queue = CompletableFuture.completedFuture(socket);
        }

        public synchronized void send(byte[] pcm) throws IOException {
            if (finished || listener.ended.get()) return;
            if (lastChunk != null) enqueue(frame(0x20, 0x01, lastChunk));
            lastChunk = pcm;
        }

        public synchronized void finish() throws IOException {
            if (finished || listener.ended.get()) return;
            finished = true;
            enqueue(frame(0x22, 0x01, lastChunk == null ? new byte[0] : lastChunk));
            lastChunk = null;
        }

        private void enqueue(ByteBuffer frame) throws IOException {
            if (outstanding >= 12) throw new IOException("Upstream write queue is full");
            outstanding++;
            queue = queue.thenCompose(ignored -> socket.sendBinary(frame, true));
            queue.whenComplete((ignored, failure) -> {
                synchronized (this) { outstanding--; }
                if (failure != null) listener.fail("语音连接中断，可以继续打字。");
            });
        }

        public void close() {
            listener.ended.set(true);
            socket.abort();
        }
    }

    private final class ResponseListener implements WebSocket.Listener {
        private final Consumer<String> transcript;
        private final Runnable complete;
        private final Consumer<String> error;
        private final String requestId;
        private final AtomicBoolean ended = new AtomicBoolean();
        private final ByteArrayOutputStream fragments = new ByteArrayOutputStream();

        private ResponseListener(Consumer<String> transcript, Runnable complete, Consumer<String> error, String requestId) {
            this.transcript = transcript;
            this.complete = complete;
            this.error = error;
            this.requestId = requestId;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket socket, ByteBuffer data, boolean last) {
            try {
                if (data.remaining() > MAX_RESPONSE_BYTES - fragments.size()) throw new IOException("Oversize ASR response");
                byte[] part = new byte[data.remaining()];
                data.get(part);
                fragments.write(part);
                if (last) {
                    readResponse(ByteBuffer.wrap(fragments.toByteArray()));
                    fragments.reset();
                }
            } catch (IOException | RuntimeException failure) {
                log.warn("无法读取豆包流式识别响应，requestId={}，type={}", requestId, failure.getClass().getSimpleName());
                fail("语音识别返回异常，可以继续打字。");
            } finally {
                if (ended.get()) socket.abort();
                else socket.request(1);
            }
            return CompletableFuture.completedFuture(null);
        }

        private void readResponse(ByteBuffer data) throws IOException {
            int header = Byte.toUnsignedInt(data.get());
            int typeAndFlags = Byte.toUnsignedInt(data.get());
            int compression = data.get() & 0xf;
            int headerSize = (header & 0xf) * 4;
            if ((header >> 4) != 1 || headerSize < 4 || headerSize > data.limit()) throw new IOException("Malformed ASR header");
            data.position(headerSize);
            int type = typeAndFlags >> 4;
            if (type == 15) {
                log.warn("豆包流式识别返回错误，requestId={}，vendorCode={}", requestId, data.getInt());
                fail("语音识别服务拒绝了请求，可以继续打字。");
                return;
            }
            if (type != 9) throw new IOException("Unexpected ASR message type");
            if ((typeAndFlags & 1) != 0) data.getInt();
            int size = data.getInt();
            if (size < 0 || size != data.remaining()) throw new IOException("Malformed ASR payload length");
            byte[] payload = new byte[size];
            data.get(payload);
            if (compression == 1) {
                try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(payload))) {
                    payload = gzip.readNBytes(MAX_RESPONSE_BYTES + 1);
                }
                if (payload.length > MAX_RESPONSE_BYTES) throw new IOException("Oversize decoded ASR response");
            } else if (compression != 0) {
                throw new IOException("Unexpected ASR compression");
            }
            if (payload.length != 0 && !ended.get()) {
                String text = json.readTree(payload).path("result").path("text").asText("");
                if (!text.isBlank()) transcript.accept(text);
            }
            if ((typeAndFlags & 2) != 0 && ended.compareAndSet(false, true)) complete.run();
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int status, String reason) {
            fail("语音连接已结束，可以继续打字。");
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            fail("语音连接中断，可以继续打字。");
        }

        private void fail(String message) {
            if (ended.compareAndSet(false, true)) error.accept(message);
        }
    }
}
