package com.aiagent.llm.tool;

import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * 工具服务
 *
 * 小白讲解：
 * 这个类专门负责"工具调用"这件事。
 * 目前支持的工具：
 * 1. 时间查询 —— 用户问"现在几点了"
 * 2. 计算器 —— 用户问"234 * 567 等于多少"
 */
@Slf4j
@Service
public class ToolService {

    /** 预编译的数学表达式正则（避免每次调用都重新编译，提升性能） */
    private static final Pattern MATH_PATTERN = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(\\d+(?:\\.\\d+)?)"
    );

    /**
     * 尝试使用工具
     *
     * 小白讲解：
     * 根据用户消息的内容，判断是否需要调用工具：
     * - 如果用户问的是时间/日期 → 调用时间工具
     * - 如果用户问的是数学计算 → 调用计算器工具
     * - 都不是 → 返回 null，表示没有适用的工具
     *
     * @param message 用户消息
     * @return 工具调用结果，如果没有适用的工具则返回 null
     */
    public String tryUseTools(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        String lower = message.toLowerCase();

        // 工具1：时间查询
        if (isTimeQuery(lower)) return "当前时间: " + getCurrentTime();
        if (isDateQuery(lower)) return "当前日期和时间: " + getCurrentTime();

        // 工具2：数学计算
        if (MATH_PATTERN.matcher(message).find()) {
            return "计算结果: " + calculator(message);
        }

        return null;
    }

    /**
     * 判断是否为时间查询
     *
     * 小白讲解：提取判断逻辑后，if 条件变成自然语言，一眼看懂
     */
    private boolean isTimeQuery(String message) {
        return message.contains("现在") && anyContains(message, "几点", "时间", "日期");
    }

    /**
     * 判断是否为日期查询
     */
    private boolean isDateQuery(String message) {
        return message.contains("今天") && anyContains(message, "日期", "几号", "星期");
    }

    /**
     * 判断文本是否包含任意一个关键词
     *
     * 小白讲解：anyContains("你好世界", "你好", "再见") → true
     * 比写多个 || 更简洁，关键词多了也不会变得很长
     */
    private boolean anyContains(String text, String... keywords) {
        return Arrays.stream(keywords).anyMatch(text::contains);
    }

    /**
     * 工具：获取当前时间
     */
    @Tool("获取当前系统时间")
    public String getCurrentTime() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm:ss"));
    }

    /**
     * 工具：简单计算器
     *
     * 小白讲解：
     * 从用户消息中提取数学表达式（如 "234 * 567"），
     * 然后计算结果。使用 switch 表达式替代传统 switch，更简洁。
     *
     * @param expression 包含数学表达式的文本
     * @return 计算结果，如 "234 * 567 = 132678.0"
     */
    @Tool("执行简单的数学计算（加减乘除）")
    public String calculator(String expression) {
        try {
            java.util.regex.Matcher m = MATH_PATTERN.matcher(expression);

            if (m.find()) {
                double a = Double.parseDouble(m.group(1));
                String op = m.group(2);
                double b = Double.parseDouble(m.group(3));

                double result = switch (op) {
                    case "+" -> a + b;
                    case "-" -> a - b;
                    case "*" -> a * b;
                    case "/" -> b == 0 ? Double.NaN : a / b;
                    default -> Double.NaN;
                };

                if (Double.isNaN(result)) {
                    return "错误：不支持的运算或除数为0";
                }
                return a + " " + op + " " + b + " = " + result;
            }
            return "无法解析数学表达式";
        } catch (Exception e) {
            return "计算出错: " + e.getMessage();
        }
    }
}
