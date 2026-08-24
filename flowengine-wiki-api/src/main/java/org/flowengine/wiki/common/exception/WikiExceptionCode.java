package org.flowengine.wiki.common.exception;

/**
 * 知识库异常码枚举
 */
public enum WikiExceptionCode {

    ARTICLE_NOT_FOUND("WIKI_001", "词条不存在"),
    ARTICLE_TITLE_DUPLICATE("WIKI_002", "词条标题已存在"),
    ARTICLE_NOT_PUBLISHED("WIKI_003", "词条未发布"),
    ARTICLE_CANNOT_DELETE("WIKI_004", "词条无法删除"),
    ARTICLE_ALREADY_LIKED("WIKI_005", "已点赞过该词条"),
    ARTICLE_NOT_LIKED("WIKI_006", "未点赞该词条"),
    ARTICLE_ALREADY_FAVORITED("WIKI_007", "已收藏过该词条"),
    ARTICLE_NOT_FAVORITED("WIKI_008", "未收藏该词条"),

    CATEGORY_NOT_FOUND("WIKI_101", "分类不存在"),
    CATEGORY_HAS_ENTRIES("WIKI_102", "分类下存在词条，无法删除"),
    CATEGORY_CODE_DUPLICATE("WIKI_103", "分类编码已存在"),

    VERSION_NOT_FOUND("WIKI_201", "版本不存在"),

    PERMISSION_DENIED("WIKI_301", "权限不足");

    private final String code;
    private final String message;

    WikiExceptionCode(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
