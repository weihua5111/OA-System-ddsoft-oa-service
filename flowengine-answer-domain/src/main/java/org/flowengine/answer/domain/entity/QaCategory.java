package org.flowengine.answer.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答分类。
 * 20261126-chenweihua：纯 POJO，字段与 qa_category 迁移列一一对应；
 * status char(1)（0 启用 / 1 停用），删除保护（分类下有题禁删）由应用层
 * 调 QuestionRepository.countByCategory 判定。
 */
@Data
public class QaCategory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    /** 展示排序，小值在前 */
    private Integer sort;

    /** char(1)：0 启用 / 1 停用 */
    private String status;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
