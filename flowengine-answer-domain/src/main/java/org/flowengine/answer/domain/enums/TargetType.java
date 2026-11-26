package org.flowengine.answer.domain.enums;

/**
 * 点赞/评论目标类型。
 * 20261126-chenweihua：qa_like.target_type / qa_comment.target_type varchar(10)，
 * question=问题、answer=回答。收藏与邀请只作用于问题，无 target_type 列。
 */
public enum TargetType {

    /** 目标为问题 */
    QUESTION("question"),
    /** 目标为回答 */
    ANSWER("answer");

    private final String code;

    TargetType(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
