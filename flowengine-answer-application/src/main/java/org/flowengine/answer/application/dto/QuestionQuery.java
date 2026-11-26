package org.flowengine.answer.application.dto;

import lombok.Data;

/**
 * 问答广场分页查询入参。
 * 20261126-chenweihua：tab=latest/hot/bounty/unanswered（空默认 latest）；
 * pageNum/pageSize 用 Integer 承载缺省，服务内归一（默认 1/10，pageSize 上限 100）。
 */
@Data
public class QuestionQuery {

    /** 页签：latest/hot/bounty/unanswered */
    private String tab;

    /** 分类筛选（可空） */
    private Long categoryId;

    /** 标签筛选（可空） */
    private Long tagId;

    /** 关键词（title/content_text ILIKE，可空） */
    private String keyword;

    /** 状态筛选：open/resolved/closed（可空；管理端问题管理用，广场不传） */
    private String status;

    /** 页码，缺省 1 */
    private Integer pageNum;

    /** 页大小，缺省 10，上限 100 */
    private Integer pageSize;
}
