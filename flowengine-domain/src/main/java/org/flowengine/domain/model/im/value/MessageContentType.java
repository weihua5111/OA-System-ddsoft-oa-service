package org.flowengine.domain.model.im.value;

import java.util.Objects;

/**
 * 消息内容类型值对象
 * <p>
 * DDD约束：
 * - 值对象是不可变的
 * - 使用 record 实现
 * - 静态工厂方法提供集中构造入口
 * - 自定义 equals/hashCode 基于 code 字段比较
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public record MessageContentType(
    String code,
    String description
) {
    public static final MessageContentType TEXT = new MessageContentType("TEXT", "文本消息");
    public static final MessageContentType IMAGE = new MessageContentType("IMAGE", "图片消息");
    public static final MessageContentType FILE = new MessageContentType("FILE", "文件消息");
    public static final MessageContentType CODE = new MessageContentType("CODE", "代码消息");
    public static final MessageContentType AUDIO = new MessageContentType("AUDIO", "音频消息");
    public static final MessageContentType VIDEO = new MessageContentType("VIDEO", "视频消息");
    public static final MessageContentType CUSTOM = new MessageContentType("CUSTOM", "自定义消息");

    public static MessageContentType fromCode(String code) {
        if (code == null || code.isBlank()) {
            return TEXT;
        }
        return switch (code.toUpperCase()) {
            case "TEXT" -> TEXT;
            case "IMAGE" -> IMAGE;
            case "FILE" -> FILE;
            case "CODE" -> CODE;
            case "AUDIO" -> AUDIO;
            case "VIDEO" -> VIDEO;
            case "CUSTOM" -> CUSTOM;
            default -> TEXT;
        };
    }

    public boolean isText() {
        return this == TEXT;
    }

    public boolean isImage() {
        return this == IMAGE;
    }

    public boolean isFile() {
        return this == FILE;
    }

    public boolean isCode() {
        return this == CODE;
    }

    public boolean isAudio() {
        return this == AUDIO;
    }

    public boolean isVideo() {
        return this == VIDEO;
    }

    public boolean isCustom() {
        return this == CUSTOM;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MessageContentType that = (MessageContentType) o;
        return Objects.equals(code, that.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
