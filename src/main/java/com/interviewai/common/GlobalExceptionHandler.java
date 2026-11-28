package com.interviewai.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import java.io.IOException;
import java.util.stream.Collectors;

/**
 * 全局异常处理器 — 统一捕获异常，返回 Result 格式。
 * <p>
 * 流式接口（SSE）的请求头带 {@code Accept: text/event-stream}。若在进入流之前抛业务异常
 * （如限流 2009），按普通 JSON 返回会触发内容协商失败（HttpMediaTypeNotAcceptableException，
 * 客户端收到 500）。这里检测到 SSE 请求时改写为 HTTP 200 + {@code event: error} 事件，
 * 与流式接口的既有约定一致；普通请求仍返回 JSON。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @Resource
    private ObjectMapper objectMapper;

    /**
     * 业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public void handleBusinessException(BusinessException e,
                                        HttpServletRequest request,
                                        HttpServletResponse response) {
        log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        writeError(request, response, HttpStatus.OK.value(), e.getCode(), e.getMessage());
    }

    /**
     * 参数校验失败 — @Valid 校验 DTO
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public void handleMethodArgumentNotValid(MethodArgumentNotValidException e,
                                             HttpServletRequest request,
                                             HttpServletResponse response) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.warn("参数校验失败: {}", message);
        writeError(request, response, HttpStatus.BAD_REQUEST.value(), ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 参数校验失败 — @Validated 校验基本类型参数
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public void handleConstraintViolation(ConstraintViolationException e,
                                          HttpServletRequest request,
                                          HttpServletResponse response) {
        String message = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
        log.warn("参数校验失败: {}", message);
        writeError(request, response, HttpStatus.BAD_REQUEST.value(), ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 参数绑定失败
     */
    @ExceptionHandler(BindException.class)
    public void handleBindException(BindException e,
                                    HttpServletRequest request,
                                    HttpServletResponse response) {
        String message = e.getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("参数绑定失败: {}", message);
        writeError(request, response, HttpStatus.BAD_REQUEST.value(), ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 文件上传超限
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public void handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e,
                                            HttpServletRequest request,
                                            HttpServletResponse response) {
        log.warn("文件上传超限: {}", e.getMessage());
        writeError(request, response, HttpStatus.OK.value(), ResultCode.FILE_TOO_LARGE.getCode(),
                ResultCode.FILE_TOO_LARGE.getMessage());
    }

    /**
     * 未知异常 — 兜底处理
     */
    @ExceptionHandler(Exception.class)
    public void handleException(Exception e,
                                HttpServletRequest request,
                                HttpServletResponse response) {
        log.error("系统异常: ", e);
        writeError(request, response, HttpStatus.INTERNAL_SERVER_ERROR.value(),
                ResultCode.INTERNAL_ERROR.getCode(), ResultCode.INTERNAL_ERROR.getMessage());
    }

    /**
     * 统一写出错误响应。SSE 请求返回 error 事件，其余返回 JSON。
     */
    private void writeError(HttpServletRequest request, HttpServletResponse response,
                            int httpStatus, int code, String message) {
        try {
            String json = objectMapper.writeValueAsString(Result.fail(code, message));
            String accept = request.getHeader("Accept");
            if (accept != null && accept.contains("text/event-stream")) {
                response.setStatus(HttpStatus.OK.value());
                response.setContentType("text/event-stream;charset=UTF-8");
                response.setHeader("Cache-Control", "no-cache, no-transform");
                response.setHeader("X-Accel-Buffering", "no");
                response.getWriter().write("event: error\ndata: " + json + "\n\n");
            } else {
                response.setStatus(httpStatus);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(json);
            }
            response.getWriter().flush();
        } catch (IOException ex) {
            log.error("错误响应写出失败: code={}", code, ex);
        }
    }
}
