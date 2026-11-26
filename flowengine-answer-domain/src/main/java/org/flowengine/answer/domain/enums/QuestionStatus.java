package org.flowengine.answer.domain.enums;

/**
 * 问题状态机。
 * 20261126-chenweihua：问答系统重构设计说明书 §3 qa_question.status（open/resolved/closed）。
 * 真实领域代码（非占位）：Task 3 起在此基础上补流转校验与 TDD 边界覆盖。
 *
 * <p>open（待解决）→ resolved（已采纳解决）；closed（已关闭）为终态，
 * 关闭后不再接受新回答。状态码与库表 varchar(10) 逐字对应，禁止在服务层散落字符串字面量。
 */
public enum QuestionStatus {

    /** 待解决：可回答、可评论、可设悬赏 */
    OPEN("open"),
    /** 已解决：已采纳答案，积分转移完成 */
    RESOLVED("resolved"),
    /** 已关闭：作者或管理员关闭，只读 */
    CLOSED("closed");

    private final String code;

    QuestionStatus(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}