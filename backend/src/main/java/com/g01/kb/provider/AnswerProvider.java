package com.g01.kb.provider;

/**
 * 作答方式：AI 自动作答或医护人工作答
 */
public enum AnswerProvider {

    AI,
    MANUAL;

    public static AnswerProvider of(String value) {
        return "MANUAL".equalsIgnoreCase(value) ? MANUAL : AI;
    }
}