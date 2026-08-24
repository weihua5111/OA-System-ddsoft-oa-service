package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - 通讯录权限配置实体
 * 
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_address_permission")
public class AddressPermission implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 配置信息 ====================
    /** 配置名称 */
    private String configName;

    /** 配置类型，default-默认权限，custom-自定义权限 */
    private String configType;

    /** 权限动作，view-查看，edit-编辑，delete-删除 */
    private String permissionAction;

    // ==================== 启用状态 ====================
    /** 是否启用，0-禁用，1-启用 */
    private String isEnabled;

    // ==================== 生效范围 ====================
    /** 生效用户ID列表（逗号分隔） */
    private String effectiveUser;

    /** 生效部门ID列表（逗号分隔） */
    private String effectiveDept;

    /** 生效角色ID列表（逗号分隔） */
    private String effectiveRole;

    // ==================== 权限范围配置 ====================
    /** 可见范围类型，all-所有人，dept-本部门，custom-自定义 */
    private String scopeType;

    /** 可见部门ID列表（JSON） */
    private String scopeDeptIds;

    /** 可见用户ID列表（JSON） */
    private String scopeUserIds;

    // ==================== 查看权限配置 ====================
    /** 查看所有字段 */
    private Integer viewAllFields;

    /** 可查看的字段列表（JSON） */
    private String viewFields;

    /** 隐藏字段列表（JSON） */
    private String hiddenFields;

    // ==================== 编辑权限配置 ====================
    /** 编辑所有字段 */
    private Integer editAllFields;

    /** 可编辑的字段列表（JSON） */
    private String editFields;

    // ==================== 高级权限配置 ====================
    /** 允许导出 */
    private Integer exportEnabled;

    /** 允许打印 */
    private Integer printEnabled;

    /** 允许分享 */
    private Integer shareEnabled;

    // ==================== 限制配置 ====================
    /** 每天最大查看次数 */
    private Integer maxViewCount;

    /** 每天最大导出次数 */
    private Integer maxExportCount;

    // ==================== 通用字段 ====================
    /** 内容/备注 */
    private String content;

    /** 排序 */
    private Integer sort;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // 显式 getter/setter 方法（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getConfigName() { return configName; }
    public void setConfigName(String configName) { this.configName = configName; }
    public String getConfigType() { return configType; }
    public void setConfigType(String configType) { this.configType = configType; }
    public String getPermissionAction() { return permissionAction; }
    public void setPermissionAction(String permissionAction) { this.permissionAction = permissionAction; }
    public String getIsEnabled() { return isEnabled; }
    public void setIsEnabled(String isEnabled) { this.isEnabled = isEnabled; }
    public String getEffectiveUser() { return effectiveUser; }
    public void setEffectiveUser(String effectiveUser) { this.effectiveUser = effectiveUser; }
    public String getEffectiveDept() { return effectiveDept; }
    public void setEffectiveDept(String effectiveDept) { this.effectiveDept = effectiveDept; }
    public String getEffectiveRole() { return effectiveRole; }
    public void setEffectiveRole(String effectiveRole) { this.effectiveRole = effectiveRole; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getScopeDeptIds() { return scopeDeptIds; }
    public void setScopeDeptIds(String scopeDeptIds) { this.scopeDeptIds = scopeDeptIds; }
    public String getScopeUserIds() { return scopeUserIds; }
    public void setScopeUserIds(String scopeUserIds) { this.scopeUserIds = scopeUserIds; }
    public Integer getViewAllFields() { return viewAllFields; }
    public void setViewAllFields(Integer viewAllFields) { this.viewAllFields = viewAllFields; }
    public String getViewFields() { return viewFields; }
    public void setViewFields(String viewFields) { this.viewFields = viewFields; }
    public String getHiddenFields() { return hiddenFields; }
    public void setHiddenFields(String hiddenFields) { this.hiddenFields = hiddenFields; }
    public Integer getEditAllFields() { return editAllFields; }
    public void setEditAllFields(Integer editAllFields) { this.editAllFields = editAllFields; }
    public String getEditFields() { return editFields; }
    public void setEditFields(String editFields) { this.editFields = editFields; }
    public Integer getExportEnabled() { return exportEnabled; }
    public void setExportEnabled(Integer exportEnabled) { this.exportEnabled = exportEnabled; }
    public Integer getPrintEnabled() { return printEnabled; }
    public void setPrintEnabled(Integer printEnabled) { this.printEnabled = printEnabled; }
    public Integer getShareEnabled() { return shareEnabled; }
    public void setShareEnabled(Integer shareEnabled) { this.shareEnabled = shareEnabled; }
    public Integer getMaxViewCount() { return maxViewCount; }
    public void setMaxViewCount(Integer maxViewCount) { this.maxViewCount = maxViewCount; }
    public Integer getMaxExportCount() { return maxExportCount; }
    public void setMaxExportCount(Integer maxExportCount) { this.maxExportCount = maxExportCount; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    // ==================== 常量定义 ====================
    public static final String CONFIG_TYPE_DEFAULT = "default";
    public static final String CONFIG_TYPE_CUSTOM = "custom";

    public static final String PERMISSION_ACTION_VIEW = "view";
    public static final String PERMISSION_ACTION_EDIT = "edit";
    public static final String PERMISSION_ACTION_DELETE = "delete";

    public static final String SCOPE_TYPE_ALL = "all";
    public static final String SCOPE_TYPE_DEPT = "dept";
    public static final String SCOPE_TYPE_CUSTOM = "custom";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}
