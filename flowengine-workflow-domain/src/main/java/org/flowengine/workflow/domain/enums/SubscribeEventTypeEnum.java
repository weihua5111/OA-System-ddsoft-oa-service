package org.flowengine.workflow.domain.enums;

import lombok.Getter;

/**
 * 订阅事件类型枚举
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum SubscribeEventTypeEnum {

    START("START", "流程发起"),
    APPROVE("APPROVE", "审批通过"),
    REJECT("REJECT", "审批驳回"),
    COMPLETE("COMPLETE", "流程完成"),
    CANCEL("CANCEL", "流程取消"),
    COMMENT("COMMENT", "新增评论"),
    TRANSFER("TRANSFER", "任务转交"),
    DELEGATE("DELEGATE", "任务委托"),
    ADD_SIGN("ADD_SIGN", "加签"),
    URGE("URGE", "催办");

    private final String code;
    private final String description;

    SubscribeEventTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static SubscribeEventTypeEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return APPROVE;
        }
        for (SubscribeEventTypeEnum type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return APPROVE;
    }
}
