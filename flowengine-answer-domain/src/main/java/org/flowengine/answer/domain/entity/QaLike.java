package org.flowengine.answer.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 点赞记录。
 * 20261126-chenweihua：纯 POJO，字段与 qa_like 迁移列一一对应；
 * (user_id, target_type, target_id) 局部唯一——冲突即视为已赞，幂等不重复计数。
 */
@Data
public class QaLike implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long userId;

    /** question / answer，见 TargetType */
    private String targetType;

    private Long targetId;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
