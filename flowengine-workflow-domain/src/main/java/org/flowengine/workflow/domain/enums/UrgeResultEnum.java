package org.flowengine.workflow.domain.enums;

import lombok.Getter;

/**
 * 催办结果枚举
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum UrgeResultEnum {

    SUCCESS("SUCCESS", "催办成功"),
    FAILED("FAILED", "催办失败"),
    SKIPPED("SKIPPED", "跳过-已在流程中"),
    NO_TARGET("NO_TARGET", "无待办对象"),
    PROCESS_COMPLETED("PROCESS_COMPLETED", "流程已结束"),
    USER_NOT_FOUND("USER_NOT_FOUND", "用户不存在"),
    NOT_ALLOWED("NOT_ALLOWED", "无权催办");

    private final String code;
    private final String description;

    UrgeResultEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static UrgeResultEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return SUCCESS;
        }
        for (UrgeResultEnum result : values()) {
            if (result.code.equalsIgnoreCase(code)) {
                return result;
            }
        }
        return SUCCESS;
    }
}
