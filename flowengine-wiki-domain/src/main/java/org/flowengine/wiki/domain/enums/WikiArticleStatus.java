package org.flowengine.wiki.domain.enums;

import lombok.Getter;

/**
 * 文档状态机。
 * 20261127-chenweihua：draft（草稿，仅作者/管理员可见）→ published（全员可见）
 * → archived（归档，只读且不再出现在普通列表）；published 可再次编辑（版本 +1）。
 */
@Getter
public enum WikiArticleStatus {

    DRAFT("draft"),
    PUBLISHED("published"),
    ARCHIVED("archived");

    private final String code;

    WikiArticleStatus(String code) {
        this.code = code;
    }
}
