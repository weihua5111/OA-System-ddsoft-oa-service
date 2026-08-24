package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * 部门更新领域事件
 *
 * @author 陈伟华
 * @since 2026-04-11
 */
@Getter
public class DeptUpdatedEvent extends DomainEvent {

    /** 部门名称 */
    private final String deptName;

    /** 父部门ID */
    private final Long parentId;

    /** 祖级列表 */
    private final String ancestors;

    /** 部门状态 */
    private final String status;

    /** 部门类别 */
    private final String deptCategory;

    /** 排序号 */
    private final Integer orderNum;

    /** 负责人 */
    private final String leaderName;

    /** 联系电话 */
    private final String phone;

    /** 邮箱 */
    private final String email;

    /** 租户ID */
    private final String tenantId;

    /** 更新者 */
    private final String updatedBy;

    @Builder
    public DeptUpdatedEvent(Object source, Long aggregateId, Long version,
            String deptName, Long parentId, String ancestors, String status,
            String deptCategory, Integer orderNum, String leaderName,
            String phone, String email, String tenantId, String updatedBy) {
        super(source, "SysDept", String.valueOf(aggregateId), version, "DeptUpdatedEvent");
        this.deptName = deptName;
        this.parentId = parentId;
        this.ancestors = ancestors;
        this.status = status;
        this.deptCategory = deptCategory;
        this.orderNum = orderNum;
        this.leaderName = leaderName;
        this.phone = phone;
        this.email = email;
        this.tenantId = tenantId;
        this.updatedBy = updatedBy;
    }

    @Override
    public String getEventType() { return "DeptUpdatedEvent"; }

    @Override
    public String getEventDescription() { return "Dept updated: " + deptName; }
}
