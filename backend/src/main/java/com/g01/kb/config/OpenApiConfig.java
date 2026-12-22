package com.g01.kb.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / OpenAPI 文档配置
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI kbOpenApi() {
        return new OpenAPI().info(new Info()
                .title("智能知识库问答平台 API")
                .description("G01 课程设计后端接口文档")
                .version("0.0.1"));
    }
}