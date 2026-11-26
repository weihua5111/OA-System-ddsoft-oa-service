package org.flowengine.answer.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 收藏记录（仅问题可收藏）。
 * 20261126-chenweihua：纯 POJO，字段与 qa_collect 迁移列一一对应；
 * (user_id, question_id) 局部唯一防重复收藏。
 */
@Data
public class QaCollect implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long userId;

    private Long questionId;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
