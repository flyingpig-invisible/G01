package com.g01.kb.ai;

import java.util.List;

/**
 * AI 能力抽象：便于替换实现或降级
 */
public interface AiClient {

    /** 对话生成 */
    String chat(String systemPrompt, String userPrompt);

    /** 单条文本向量化 */
    List<Double> embed(String text);

    /** 批量文本向量化，返回顺序与入参一致 */
    List<List<Double>> embedBatch(List<String> texts);

    /** 是否已配置可用的 API Key */
    boolean available();
}