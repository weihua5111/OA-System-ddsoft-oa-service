package org.flowengine.domain.model.tenant.aggregate;

/**
 * 租户配额值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public class TenantQuota {

    private Integer maxUsers;
    private Integer maxStorage;
    private Integer maxFlows;

    public TenantQuota() {}

    public TenantQuota(Integer maxUsers, Integer maxStorage, Integer maxFlows) {
        this.maxUsers = maxUsers;
        this.maxStorage = maxStorage;
        this.maxFlows = maxFlows;
    }

    public Integer getMaxUsers() { return maxUsers; }
    public void setMaxUsers(Integer maxUsers) { this.maxUsers = maxUsers; }
    public Integer getMaxStorage() { return maxStorage; }
    public void setMaxStorage(Integer maxStorage) { this.maxStorage = maxStorage; }
    public Integer getMaxFlows() { return maxFlows; }
    public void setMaxFlows(Integer maxFlows) { this.maxFlows = maxFlows; }
}
