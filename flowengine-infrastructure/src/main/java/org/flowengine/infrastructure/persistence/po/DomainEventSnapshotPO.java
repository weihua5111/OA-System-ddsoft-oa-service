package org.flowengine.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260409-ChenWeihua-新增：领域事件快照持久化对象
 *
 * @author ChenWeihua
 */
@Data
@TableName("domain_event_snapshots")
public class DomainEventSnapshotPO {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 聚合根ID
     */
    private Long aggregateId;

    /**
     * 聚合根类型
     */
    private String aggregateType;

    /**
     * 快照数据（JSON格式）
     */
    private String snapshotData;

    /**
     * 版本号
     */
    private Long version;

    /**
     * 快照创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 租户ID
     */
    private String tenantId;

    /**
     * 是否删除
     */
    @TableLogic
    private Boolean deleted;
}
