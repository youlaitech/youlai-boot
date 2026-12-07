package com.youlai.boot.support.ai;

import cn.hutool.core.util.StrUtil;
import com.youlai.boot.common.exception.BusinessException;
import com.youlai.boot.common.result.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * OpenAI 兼容接口的对话服务实现
 *
 * @author Ray.Hao
 * @since 4.15.2
 */
@Service
@EnableConfigurationProperties(AiProperties.class)
@Slf4j
public class OpenAiChatServiceImpl implements AiChatService {

    private static final String CHAT_COMPLETIONS_PATH = "/chat/completions";

    private static final String DISABLED_MESSAGE =
            "AI 功能未开启，请配置 ai.openai.api-key 并将 ai.model.chat 置为 openai";

    private final RestClient restClient;

    private final AiProperties properties;

    private final JsonMapper jsonMapper;

    private final String modelType;

    public OpenAiChatServiceImpl(RestClient.Builder builder, AiProperties properties, JsonMapper jsonMapper,
                                 @Value("${ai.model.chat:}") String modelType) {
        this.restClient = builder.build();
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.modelType = modelType;
    }

    @Override
    public String chat(String systemPrompt, String userPrompt) {
        return execute("chat", () -> request(systemPrompt, userPrompt).trim());
    }

    @Override
    public <T> T chatEntity(String systemPrompt, String userPrompt, Class<T> type) {
        return execute("chatEntity(" + type.getSimpleName() + ")", () -> jsonMapper.readValue(
                jsonContent(request(structuredPrompt(systemPrompt, type), userPrompt)), type));
    }

    @Override
    public List<Map<String, Object>> chatJsonList(String systemPrompt, String userPrompt) {
        String prompt = systemPrompt + "\n\n只输出 JSON 数组，不要输出 Markdown 或解释";
        return execute("chatJsonList", () -> jsonMapper.readValue(
                jsonContent(request(prompt, userPrompt)), new TypeReference<>() {
                }));
    }

    /**
     * 调用模型并返回文本内容
     */
    private String request(String systemPrompt, String userPrompt) {
        ensureConfigured();

        AiProperties.Chat chat = properties.getChat();
        Map<String, Object> body = new LinkedHashMap<>(chat.getExtraBody());
        body.put("model", chat.getModel());
        if (chat.getTemperature() != null) {
            body.put("temperature", chat.getTemperature());
        }
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));

        String response = restClient.post()
                .uri(endpoint())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(jsonMapper.writeValueAsString(body))
                .retrieve()
                .body(String.class);
        if (response == null) {
            throw new IllegalStateException("AI 响应为空");
        }

        JsonNode content = jsonMapper.readTree(response).path("choices").path(0).path("message").path("content");
        if (!content.isString()) {
            throw new IllegalStateException("AI 响应缺少 choices[0].message.content");
        }
        return content.asText();
    }

    /**
     * 校验模型配置是否完整
     */
    private void ensureConfigured() {
        AiProperties.Chat chat = properties.getChat();
        if (!"openai".equals(modelType) || StrUtil.isBlank(properties.getBaseUrl())
                || StrUtil.isBlank(properties.getApiKey()) || chat == null || StrUtil.isBlank(chat.getModel())) {
            throw new BusinessException(DISABLED_MESSAGE);
        }
    }

    /**
     * 拼接模型接口地址
     */
    private String endpoint() {
        String baseUrl = properties.getBaseUrl();
        return (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl) + CHAT_COMPLETIONS_PATH;
    }

    /**
     * 补充结构化输出约束
     */
    private String structuredPrompt(String systemPrompt, Class<?> type) {
        return systemPrompt + "\n\n只输出 JSON 对象，不要输出 Markdown 或解释。JSON 结构：\n"
                + jsonMapper.writeValueAsString(sample(type));
    }

    /**
     * 按类型生成 JSON 结构示例
     */
    private Object sample(Type type) {
        if (type instanceof ParameterizedType parameterizedType) {
            Type rawType = parameterizedType.getRawType();
            if (rawType == List.class) {
                return Collections.singletonList(sample(parameterizedType.getActualTypeArguments()[0]));
            }
            if (rawType == Map.class) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("key", sample(parameterizedType.getActualTypeArguments()[1]));
                return map;
            }
            return sample(rawType);
        }
        if (!(type instanceof Class<?> clazz) || clazz == Object.class) {
            return null;
        }
        if (clazz == String.class || clazz == Character.class || clazz == char.class || clazz.isEnum()) {
            return "string";
        }
        if (clazz == Boolean.class || clazz == boolean.class) {
            return true;
        }
        if (Number.class.isAssignableFrom(clazz) || clazz.isPrimitive()) {
            return 0;
        }
        if (clazz == List.class) {
            return Collections.emptyList();
        }
        if (clazz == Map.class) {
            return Collections.emptyMap();
        }

        Map<String, Object> object = new LinkedHashMap<>();
        for (Field field : clazz.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                continue;
            }
            object.put(field.getName(), sample(field.getGenericType()));
        }
        return object;
    }

    /**
     * 移除模型返回的 Markdown 代码围栏
     */
    private String jsonContent(String content) {
        String text = content.trim();
        if (!text.startsWith("```")) {
            return text;
        }
        int firstLineEnd = text.indexOf('\n');
        int lastFence = text.lastIndexOf("```");
        if (firstLineEnd < 0 || lastFence <= firstLineEnd) {
            return text;
        }
        return text.substring(firstLineEnd + 1, lastFence).trim();
    }

    /**
     * 统一记录调用日志并转换异常
     */
    private <T> T execute(String operation, Supplier<T> call) {
        log.info("AI 调用开始, {}", operation);
        long start = System.currentTimeMillis();
        try {
            T result = call.get();
            log.info("AI 调用完成, {} 耗时 {} ms", operation, System.currentTimeMillis() - start);
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("AI 调用失败, {} 耗时 {} ms", operation, System.currentTimeMillis() - start, e);
            throw translate(e);
        }
    }

    /**
     * 把模型调用异常转成可展示的提示
     */
    private BusinessException translate(RuntimeException e) {
        String detail = collectMessage(e);
        if (StrUtil.isBlank(detail)) {
            detail = e.getClass().getSimpleName();
        }
        String text = detail.toLowerCase(Locale.ROOT);

        if (text.contains("invalid_api_key") || text.contains("invalidapikey")
                || text.contains("incorrect api key") || text.contains("apikey must not be empty")
                || text.contains("401") || text.contains("unauthorized")) {
            return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                    "AI 密钥无效或未配置，请检查 ai.openai.api-key");
        }
        if (text.contains("rate limit") || text.contains("throttling") || text.contains("429")) {
            return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                    "AI 请求过于频繁，请稍后重试");
        }
        if (text.contains("allocationquota") || text.contains("freetieronly") || text.contains("arrearage")
                || text.contains("insufficient_quota") || text.contains("quota") || text.contains("free tier")
                || text.contains("exhausted") || text.contains("in good standing")
                || text.contains("额度") || text.contains("欠费")) {
            return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                    "AI 模型额度已用尽或免费额度已过期，请在模型服务平台充值或更换模型");
        }
        if (text.contains("model.notfound") || text.contains("model_not_found")
                || text.contains("model not exist") || text.contains("model_not_supported")) {
            return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                    "AI 模型不存在或已下线，请检查 ai.openai.chat.model");
        }
        if (text.contains("403") || text.contains("permission denied") || text.contains("access denied")) {
            return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                    "AI 服务拒绝访问，请确认密钥有效且账号已开通该模型");
        }
        if (text.contains("404")) {
            return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                    "AI 接口地址不存在，请检查 ai.openai.base-url");
        }
        if (e instanceof ResourceAccessException || text.contains("timed out")
                || text.contains("connection refused") || text.contains("unknownhost")) {
            return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                    "AI 服务连接失败或响应超时，请检查网络与 ai.openai.base-url");
        }
        if (text.contains("500") || text.contains("502") || text.contains("503")
                || text.contains("service unavailable")) {
            return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                    "AI 服务暂时不可用，请稍后重试");
        }
        return new BusinessException(ResultCode.THIRD_PARTY_SERVICE_ERROR,
                "AI 调用失败：" + StrUtil.maxLength(detail, 200));
    }

    /**
     * 拼接异常链与响应体信息
     */
    private String collectMessage(RuntimeException e) {
        StringBuilder message = new StringBuilder(StrUtil.blankToDefault(e.getMessage(), StrUtil.EMPTY));
        if (e instanceof RestClientResponseException responseException) {
            message.append(' ').append(responseException.getResponseBodyAsString());
        }
        Throwable cause = e.getCause();
        for (int i = 0; cause != null && i < 5; i++) {
            if (StrUtil.isNotBlank(cause.getMessage())) {
                message.append(' ').append(cause.getMessage());
            }
            cause = cause.getCause();
        }
        return message.toString();
    }
}
