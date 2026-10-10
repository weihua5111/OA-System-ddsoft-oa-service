package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 变更留痕。
 * 20261010-chenweihua：before/after 用 JSONB 存快照而非逐字段建列。
 *
 * <p>逐字段建列意味着每次给业务表加字段都要同步改留痕表，那是永无止境的迁移；
 * JSONB 让留痕表对业务字段完全免疫。代价是无法在库层按字段建索引查询，
 * 但留痕的查询模式是「按目标 + 时间倒序」，与字段无关。
 */
@Data
@Accessors(chain = true)
public class FeOkrChangeLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long cycleId;

    /** objective / key_result / cycle / score */
    private String targetType;

    private Long targetId;

    /** create / update / delete / abandon / status_change / lock / link / unlink */
    private String action;

    private String fieldName;

    /** 变更前快照 jsonb */
    private String beforeValue;

    /** 变更后快照 jsonb */
    private String afterValue;

    /** 变更原因，方案 §4 M7 要求必填 */
    private String changeReason;

    private Long operatorId;

    private String operatorName;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
