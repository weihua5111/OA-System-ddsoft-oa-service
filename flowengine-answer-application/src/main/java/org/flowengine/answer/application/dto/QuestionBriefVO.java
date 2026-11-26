package org.flowengine.answer.application.dto;

import lombok.Data;

/**
 * 相似问题推荐轻量 VO（提问防重复，similarByTitle 前 5）。
 * 20261126-chenweihua：只带跳转与判断所需的字段，不做用户/标签组装（禁无谓查询）。
 */
@Data
public class QuestionBriefVO {

    private String id;

    private String title;

    /** open/resolved/closed */
    private String status;

    private int answerCount;
}
