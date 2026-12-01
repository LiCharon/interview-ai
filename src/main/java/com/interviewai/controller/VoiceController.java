package com.interviewai.controller;

import com.interviewai.annotation.RateLimit;
import com.interviewai.common.BusinessException;
import com.interviewai.common.Result;
import com.interviewai.common.ResultCode;
import com.interviewai.utils.VolcengineAsrClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/voice")
@RequiredArgsConstructor
@Tag(name = "语音答题")
public class VoiceController {

    private static final int WAV_HEADER_SIZE = 44;
    private static final int SAMPLE_RATE = 16000;
    private static final int BYTES_PER_SAMPLE = 2;
    private static final int MAX_DURATION_SECONDS = 90;
    private static final int MAX_BYTES = WAV_HEADER_SIZE + SAMPLE_RATE * BYTES_PER_SAMPLE * MAX_DURATION_SECONDS;

    private final VolcengineAsrClient asrClient;

    @GetMapping("/status")
    @Operation(summary = "查看语音识别配置状态")
    public Result<Map<String, Object>> status() {
        return Result.success(Map.of("configured", asrClient.isConfigured(), "maxSeconds", MAX_DURATION_SECONDS));
    }

    @PostMapping("/transcribe")
    @Operation(summary = "将麦克风录制的 PCM WAV 转成文字")
    @RateLimit(key = "voice_transcribe", count = 12, time = 1, timeUnit = TimeUnit.MINUTES)
    public Result<Map<String, Object>> transcribe(HttpServletRequest request) {
        if (!asrClient.isConfigured()) {
            throw new BusinessException(ResultCode.AI_ERROR, "语音识别未配置，可以继续文字作答");
        }
        if (!"audio/wav".equalsIgnoreCase(request.getContentType())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "录音格式须为 WAV");
        }
        if (request.getContentLengthLong() > MAX_BYTES) {
            throw tooLong();
        }
        byte[] audio;
        try {
            audio = request.getInputStream().readNBytes(MAX_BYTES + 1);
        } catch (IOException e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "录音上传中断，请重录或直接输入");
        }
        if (audio.length > MAX_BYTES) {
            throw tooLong();
        }
        long durationMs = readWavDuration(audio);
        String transcript = asrClient.transcribe(audio);
        return Result.success(Map.of("text", transcript, "durationMs", durationMs));
    }

    private long readWavDuration(byte[] audio) {
        if (audio.length <= WAV_HEADER_SIZE) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "录音为空，请重录或直接输入");
        }
        int dataSize = audio.length - WAV_HEADER_SIZE;
        ByteBuffer wav = ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN);
        if (!hasTag(audio, 0, "RIFF") || wav.getInt(4) != audio.length - 8
                || !hasTag(audio, 8, "WAVE") || !hasTag(audio, 12, "fmt ") || wav.getInt(16) != 16
                || wav.getShort(20) != 1 || wav.getShort(22) != 1 || wav.getInt(24) != SAMPLE_RATE
                || wav.getInt(28) != SAMPLE_RATE * BYTES_PER_SAMPLE || wav.getShort(32) != BYTES_PER_SAMPLE
                || wav.getShort(34) != 16 || !hasTag(audio, 36, "data") || wav.getInt(40) != dataSize
                || dataSize % BYTES_PER_SAMPLE != 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "录音格式无效，请使用页面录音或直接输入");
        }
        return 1000L * dataSize / (SAMPLE_RATE * BYTES_PER_SAMPLE);
    }

    private boolean hasTag(byte[] audio, int offset, String tag) {
        return tag.equals(new String(audio, offset, 4, StandardCharsets.US_ASCII));
    }

    private BusinessException tooLong() {
        return new BusinessException(ResultCode.BAD_REQUEST, "单段录音最多 90 秒，请分段录制或直接输入");
    }
}
