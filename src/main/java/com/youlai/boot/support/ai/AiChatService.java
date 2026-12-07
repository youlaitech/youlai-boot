package com.youlai.boot.support.ai;

import java.util.List;
import java.util.Map;

/**
 * AI 对话服务
 *
 * @author Ray.Hao
 * @since 0.1.0
 */
public interface AiChatService {

    /**
     * 发送提示词并返回模型输出
     *
     * @param systemPrompt 系统提示词（角色与约束）
     * @param userPrompt   用户提示词（输入数据）
     * @return 模型输出文本
     */
    String chat(String systemPrompt, String userPrompt);

    /**
     * 发送提示词并映射为实体
     *
     * @param systemPrompt 系统提示词（角色与约束）
     * @param userPrompt   用户提示词（输入数据）
     * @param type         目标实体类型
     * @param <T>          实体类型
     * @return 映射后的实体
     */
    <T> T chatEntity(String systemPrompt, String userPrompt, Class<T> type);

    /**
     * 发送提示词并映射为 JSON 数组
     *
     * @param systemPrompt 系统提示词（角色与约束）
     * @param userPrompt   用户提示词（输入数据）
     * @return JSON 数组
     */
    List<Map<String, Object>> chatJsonList(String systemPrompt, String userPrompt);
}
