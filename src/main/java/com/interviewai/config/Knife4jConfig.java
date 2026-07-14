package com.interviewai.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j (Swagger) 接口文档配置
 */
@Configuration
public class Knife4jConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("AI 智能面试模拟系统 — 接口文档")
                        .version("1.0.0")
                        .description("基于 DeepSeek API 的智能面试模拟与面经知识库平台")
                        .contact(new Contact()
                                .name("开发者")
                                .email("dev@interviewai.com")));
    }
}
