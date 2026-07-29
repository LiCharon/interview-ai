package com.interviewai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步任务线程池配置
 * <p>
 * 替换 Spring 默认的 SimpleAsyncTaskExecutor（来一个任务新建一个线程），
 * 用固定大小的线程池控制并发，避免批量导入笔记时线程爆炸。
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig {

    /**
     * AI Embedding / 分块 专用线程池
     * <p>
     * 核心 4 线程常驻，忙时最多 8 线程，超过 100 个任务排队。
     * 队列满了由调用线程自己执行（CallerRunsPolicy），不会丢任务。
     */
    @Bean("embeddingExecutor")
    public ThreadPoolTaskExecutor embeddingExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("embedding-");
        // 队列满了：调用方线程自己执行，不丢任务，同时自然形成背压
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        // 线程空闲超过 60 秒回收，释放资源
        executor.setKeepAliveSeconds(60);
        // 允许核心线程超时回收
        executor.setAllowCoreThreadTimeOut(true);
        executor.initialize();
        log.info("Embedding 线程池已初始化: core=4, max=8, queue=100");
        return executor;
    }
}
