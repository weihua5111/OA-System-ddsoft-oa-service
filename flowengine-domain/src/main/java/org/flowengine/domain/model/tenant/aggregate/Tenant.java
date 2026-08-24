package org.flowengine.domain.model.tenant.aggregate;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.domain.model.tenant.value.TenantPlan;
import org.flowengine.domain.model.tenant.value.TenantStatus;

import java.time.LocalDateTime;

/**
 * 租户聚合根
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
@Setter
public class Tenant extends AggregateRoot<Tenant> {

    private String tenantCode;
    private String tenantName;
    private TenantPlan plan;
    private TenantStatus status;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private LocalDateTime expireDate;
    private LocalDateTime startDate;
    private TenantQuota quota;
    private String remark;

    public Tenant() {}

    @Builder
    public Tenant(Long id, String tenantCode, String tenantName, TenantPlan plan,
            TenantStatus status, String contactName, String contactPhone,
            String contactEmail, LocalDateTime expireDate, LocalDateTime startDate,
            TenantQuota quota, String remark, LocalDateTime createTime,
            String createBy, LocalDateTime updateTime, String updateBy,
            Long version, Boolean deleted) {
        this.id = id;
        this.tenantCode = tenantCode;
        this.tenantName = tenantName;
        this.plan = plan;
        this.status = status;
        this.contactName = contactName;
        this.contactPhone = contactPhone;
        this.contactEmail = contactEmail;
        this.expireDate = expireDate;
        this.startDate = startDate;
        this.quota = quota;
        this.remark = remark;
        this.createTime = createTime;
        this.createBy = createBy;
        this.updateTime = updateTime;
        this.updateBy = updateBy;
        this.version = version;
        this.deleted = deleted;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 事件重放逻辑
    }

    @Override
    protected Class<Tenant> getType() {
        return Tenant.class;
    }

    // ==================== 套餐升级/降级行为 ====================

    /**
     * 升级套餐
     *
     * @param targetPlan 目标套餐
     * @param operator 操作人
     */
    public void upgrade(TenantPlan targetPlan, String operator) {
        if (targetPlan == null) {
            throw new IllegalArgumentException("目标套餐不能为空");
        }
        int currentOrdinal = this.plan.ordinal();
        int targetOrdinal = targetPlan.ordinal();
        if (targetOrdinal <= currentOrdinal) {
            throw new IllegalStateException("只能升级到更高级别的套餐");
        }
        this.plan = targetPlan;
        this.updateAggregate(operator);
    }

    /**
     * 降级套餐
     *
     * @param targetPlan 目标套餐
     * @param operator 操作人
     */
    public void downgrade(TenantPlan targetPlan, String operator) {
        if (targetPlan == null) {
            throw new IllegalArgumentException("目标套餐不能为空");
        }
        int currentOrdinal = this.plan.ordinal();
        int targetOrdinal = targetPlan.ordinal();
        if (targetOrdinal >= currentOrdinal) {
            throw new IllegalStateException("只能降级到更低级别的套餐");
        }
        this.plan = targetPlan;
        this.updateAggregate(operator);
    }

    /**
     * 过期处理
     *
     * @param operator 操作人
     */
    public void expire(String operator) {
        if (this.status != TenantStatus.EXPIRED) {
            this.status = TenantStatus.EXPIRED;
            this.updateAggregate(operator);
        }
    }

    /**
     * 续期租户
     *
     * @param newExpireDate 新的过期日期
     * @param operator 操作人
     */
    public void renew(LocalDateTime newExpireDate, String operator) {
        if (newExpireDate == null || newExpireDate.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("续期日期必须晚于当前时间");
        }
        this.expireDate = newExpireDate;
        if (this.status == TenantStatus.EXPIRED) {
            this.status = TenantStatus.NORMAL;
        }
        this.updateAggregate(operator);
    }

    /**
     * 暂停租户
     *
     * @param operator 操作人
     */
    public void suspend(String operator) {
        if (this.status == TenantStatus.NORMAL) {
            this.status = TenantStatus.SUSPENDED;
            this.updateAggregate(operator);
        }
    }

    /**
     * 恢复租户
     *
     * @param operator 操作人
     */
    public void reactivate(String operator) {
        if (this.status == TenantStatus.SUSPENDED) {
            this.status = TenantStatus.NORMAL;
            this.updateAggregate(operator);
        }
    }

    /**
     * 更新联系人信息
     *
     * @param contactName 联系人姓名
     * @param contactPhone 联系人电话
     * @param contactEmail 联系人邮箱
     * @param operator 操作人
     */
    public void updateContact(String contactName, String contactPhone, String contactEmail, String operator) {
        this.contactName = contactName;
        this.contactPhone = contactPhone;
        this.contactEmail = contactEmail;
        this.updateAggregate(operator);
    }

    /**
     * 检查租户是否已过期
     */
    public boolean isExpired() {
        if (this.expireDate == null) {
            return false;
        }
        return LocalDateTime.now().isAfter(this.expireDate);
    }

    /**
     * 检查租户是否可用
     */
    public boolean isAvailable() {
        return this.status == TenantStatus.NORMAL && !isExpired();
    }

    // 显式 getter/setter（JDK 25 + proc=full 兼容）
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
    public String getTenantName() { return tenantName; }
    public void setTenantName(String tenantName) { this.tenantName = tenantName; }
    public TenantPlan getPlan() { return plan; }
    public void setPlan(TenantPlan plan) { this.plan = plan; }
    public TenantStatus getStatus() { return status; }
    public void setStatus(TenantStatus status) { this.status = status; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public LocalDateTime getExpireDate() { return expireDate; }
    public void setExpireDate(LocalDateTime expireDate) { this.expireDate = expireDate; }
    public LocalDateTime getStartDate() { return startDate; }
    public void setStartDate(LocalDateTime startDate) { this.startDate = startDate; }
    public TenantQuota getQuota() { return quota; }
    public void setQuota(TenantQuota quota) { this.quota = quota; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
