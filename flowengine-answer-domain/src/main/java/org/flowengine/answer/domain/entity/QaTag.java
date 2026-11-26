package org.flowengine.answer.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答标签。
 * 20261126-chenweihua：纯 POJO，字段与 qa_tag 迁移列一一对应；
 * name 局部唯一索引（del_flag='0'），use_count 冗余计数供热门标签排序。
 */
@Data
public class QaTag implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    /** 使用次数冗余计数，热门标签按此降序 */
    private Integer useCount;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
