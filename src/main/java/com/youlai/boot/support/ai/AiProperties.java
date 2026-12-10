package com.youlai.boot.support.ai;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OpenAI 兼容接口配置
 *
 * @since 4.16.0
 */
@Data
@ConfigurationProperties(prefix = "ai.openai")
public class AiProperties {

    private String baseUrl;

    private String apiKey;

    private Chat chat = new Chat();

    /**
     * 对话模型参数
     */
    @Data
    public static class Chat {

        private String model;

        private Double temperature;

        private Map<String, Object> extraBody = new LinkedHashMap<>();
    }
}
