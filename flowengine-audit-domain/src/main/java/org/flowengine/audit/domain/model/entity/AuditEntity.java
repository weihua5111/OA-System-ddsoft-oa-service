package org.flowengine.audit.domain.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 内控审计领域实体公共字段（id / 审计字段 / 乐观锁版本）。
 * <p>
 * 为什么领域实体不挂 ORM 注解：领域层零框架依赖（ArchUnit R3 硬约束），
 * 持久化映射由基础设施层的 *DO 承担。
 */
@Data
public abstract class AuditEntity {

    /** 业务主键（UUID，与表 id varchar(36) 对齐） */
    private String id;

    private String orgId;

    private String createdBy;

    private LocalDateTime createdAt;

    private String updatedBy;

    private LocalDateTime updatedAt;

    /** 乐观锁版本号，每次成功更新 +1 */
    private Integer version;
}