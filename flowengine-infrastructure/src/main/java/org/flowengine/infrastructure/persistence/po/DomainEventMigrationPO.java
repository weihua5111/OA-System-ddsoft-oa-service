package org.flowengine.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260409-ChenWeihua-新增：事件版本迁移记录持久化对象
 *
 * @author ChenWeihua
 */
@Data
@TableName("domain_event_migrations")
public class DomainEventMigrationPO {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 事件类型
     */
    private String eventType;

    /**
     * 源版本
     */
    private Integer fromVersion;

    /**
     * 目标版本
     */
    private Integer toVersion;

    /**
     * 迁移规则
     */
    private String migrationRule;

    /**
     * 迁移状态
     */
    private String status;

    /**
     * 执行人
     */
    private String executedBy;

    /**
     * 执行时间
     */
    private LocalDateTime executedAt;

    /**
     * 执行耗时（毫秒）
     */
    private Long executionTimeMs;

    /**
     * 已迁移数量
     */
    private Long migratedCount;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 创建人
     */
    private String createdBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
