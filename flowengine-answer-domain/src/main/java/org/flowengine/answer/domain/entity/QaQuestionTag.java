package org.flowengine.answer.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问题-标签关联。
 * 20261126-chenweihua：纯 POJO，字段与 qa_question_tag 迁移列一一对应；
 * (question_id, tag_id) 局部唯一；列表页按 questionIds 批量取回组装，禁 N+1。
 */
@Data
public class QaQuestionTag implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long questionId;

    private Long tagId;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
