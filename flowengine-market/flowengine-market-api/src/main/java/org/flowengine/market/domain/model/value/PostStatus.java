package org.flowengine.market.domain.model.value;

/**
 * 帖子状态值对象
 * <p>
 * 表示论坛帖子的状态，用于领域层业务规则校验。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public enum PostStatus {

    /** 草稿 */
    DRAFT("draft", "草稿"),

    /** 已发布 */
    PUBLISHED("published", "已发布"),

    /** 已删除 */
    DELETED("deleted", "已删除"),

    /** 已锁定 */
    LOCKED("locked", "已锁定");

    private final String code;
    private final String description;

    PostStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 根据编码获取状态
     *
     * @param code 状态编码
     * @return PostStatus
     */
    public static PostStatus fromCode(String code) {
        if (code == null) {
            return DRAFT;
        }
        for (PostStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return DRAFT;
    }

    /**
     * 判断是否已发布
     *
     * @return true-已发布
     */
    public boolean isPublished() {
        return this == PUBLISHED;
    }

    /**
     * 判断是否可以回复
     *
     * @return true-可回复
     */
    public boolean canReply() {
        return this == PUBLISHED;
    }
}
