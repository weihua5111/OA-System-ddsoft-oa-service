package org.flowengine.infrastructure.persistence.po;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 20260409-ChenWeihua-新增：领域事件持久化对象
 *
 * @author ChenWeihua
 */
@Data
@TableName("domain_events")
public class DomainEventPO {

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
     * 事件类型
     */
    private String eventType;

    /**
     * 事件ID（UUID）
     */
    private String eventId;

    /**
     * 事件数据（JSON格式）
     */
    private String eventData;

    /**
     * 事件发生时间
     */
    private LocalDateTime occurredAt;

    /**
     * 版本号
     */
    private Long version;

    /**
     * 关联ID
     */
    private String correlationId;

    /**
     * 租户ID
     */
    private String tenantId;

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
     * 乐观锁版本
     */
    @Version
    private Long lockVersion;

    /**
     * 是否删除
     */
    @TableLogic
    private Boolean deleted;

    /**
     * 20260409-ChenWeihua-新增：从领域事件转换为持久化对象
     */
    public static DomainEventPO fromDomainEvent(DomainEvent event) {
        DomainEventPO po = new DomainEventPO();
        // 将 String 的 aggregateId 转换为 Long（如果可能）
        try {
            po.setAggregateId(Long.parseLong(event.getAggregateId()));
        } catch (NumberFormatException e) {
            po.setAggregateId(null);
        }
        po.setAggregateType(event.getAggregateType());
        po.setEventType(event.getEventType());
        po.setEventId(event.getEventId());
        po.setEventData(event.toJson());
        // 将 Instant 转换为 LocalDateTime
        po.setOccurredAt(event.getOccurredOn() != null
            ? java.time.LocalDateTime.ofInstant(event.getOccurredOn(), java.time.ZoneId.systemDefault())
            : null);
        po.setVersion(event.getVersion());
        po.setDeleted(false);

        if (event.getSource() != null && event.getSource() instanceof HasTenant hasTenant) {
            po.setTenantId(hasTenant.getTenantId());
        }

        return po;
    }

    /**
     * 20260409-ChenWeihua-接口：标识事件源可获取租户ID
     */
    public interface HasTenant {
        String getTenantId();
    }
}
