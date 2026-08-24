package org.flowengine.domain.model.oa.menu.aggregate;

import lombok.Getter;
import org.flowengine.domain.AggregateRoot;

import java.time.LocalDateTime;

/**
 * OA菜单类型聚合根
 * <p>
 * 职责：
 * - 管理菜单分类信息
 * - 支持多套菜单体系
 *
 * @author ChenWeihua
 */
@Getter
public class OaMenuType extends AggregateRoot<OaMenuType> {

    /** 类型ID */
    private Long typeId;

    /** 类型名称 */
    private String typeName;

    /** 类型编码 */
    private String typeCode;

    /** 类型图标 */
    private String icon;

    /** 是否默认选中：0-否 1-是） */
    private Boolean isDefault;

    /** 排序号 */
    private Integer sort;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志：0-正常 1-删除） */
    private Boolean delFlag;

    /** 备注 */
    private String remark;

    // ==================== 显式 Getter（JDK 25 + proc=full 两阶段编译修复）====================
    public Long getTypeId() { return typeId; }
    public String getTypeName() { return typeName; }
    public String getTypeCode() { return typeCode; }
    public String getIcon() { return icon; }
    public Boolean getIsDefault() { return isDefault; }
    public Integer getSort() { return sort; }
    public String getCreateBy() { return createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public String getUpdateBy() { return updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public Boolean getDelFlag() { return delFlag; }
    public String getRemark() { return remark; }

    /**
     * 创建菜单类型
     */
    public void create(String typeName, String typeCode, String operator) {
        this.initAggregate(operator);
        this.typeName = typeName;
        this.typeCode = typeCode;
        this.delFlag = false;
        this.isDefault = false;
        this.sort = 0;
    }

    /**
     * 更新菜单类型
     */
    public void update(String typeName, String typeCode, String icon, Integer sort, String operator) {
        this.typeName = typeName;
        this.typeCode = typeCode;
        this.icon = icon;
        this.sort = sort;
        this.updateAggregate(operator);
    }

    // ==================== 业务状态方法 ====================

    /**
     * 判断菜单类型是否处于正常状态）
     */
    public boolean isNormal() {
        return this.delFlag == null || !this.delFlag;
    }

    /**
     * 判断菜单类型是否已删除）
     */
    public boolean isDeleted() {
        return this.delFlag != null && this.delFlag;
    }

    /**
     * 判断是否为默认菜单类型）
     */
    public boolean isDefault() {
        return this.isDefault != null && this.isDefault;
    }

    /**
     * 判断菜单类型是否可用
     * 可用条件：未删除
     */
    public boolean isAvailable() {
        return isNormal();
    }

    // ==================== 业务操作方法 ====================

    /**
     * 设置为默认
     */
    public void setAsDefault() {
        this.isDefault = true;
    }

    /**
     * 取消默认
     */
    public void cancelDefault() {
        this.isDefault = false;
    }

    /**
     * 标记删除
     */
    public void markDeleted(String operator) {
        this.delFlag = true;
        this.updateAggregate(operator);
    }

    /**
     * 恢复删除
     */
    public void restore(String operator) {
        this.delFlag = false;
        this.updateAggregate(operator);
    }

    /**
     * 更新图标
     */
    public void updateIcon(String icon, String operator) {
        this.icon = icon;
        this.updateAggregate(operator);
    }

    /**
     * 更新排序号
     */
    public void updateSort(Integer sort, String operator) {
        this.sort = sort;
        this.updateAggregate(operator);
    }

    /**
     * 更新备注
     */
    public void updateRemark(String remark, String operator) {
        this.remark = remark;
        this.updateAggregate(operator);
    }

    @Override
    protected Class<OaMenuType> getType() {
        return OaMenuType.class;
    }

    // ==================== MyBatis-Plus 字段映射需要的 setter ====================

    public void setTypeId(Long typeId) {
        this.typeId = typeId;
    }

    public void setTypeName(String typeName) {
        this.typeName = typeName;
    }

    public void setTypeCode(String typeCode) {
        this.typeCode = typeCode;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public void setIsDefault(Boolean isDefault) {
        this.isDefault = isDefault;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public void setDelFlag(Boolean delFlag) {
        this.delFlag = delFlag;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    @Override
    public void applyEvent(org.flowengine.domain.event.DomainEvent event) {
        // OaMenuType events not yet implemented
    }
}
