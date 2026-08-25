package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-陈伟华-文件过滤规则 PO
 */
@Data
@TableName("fe_file_filtering_rule")
public class FeFileFilteringRulePO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联文件ID（可选，为空表示全局规则） */
    private Long fileId;

    /** 规则名称 */
    private String ruleName;

    /** 规则类型: 1=白名单 2=黑名单 */
    private String ruleType;

    /** 权限对象ID（用户ID/角色ID/部门ID） */
    private String supportObjId;

    /** 权限对象类型: 1=用户 2=角色 3=部门 */
    private String supportObjType;

    /** JSON格式的过滤规则 */
    private String filteringRule;

    /** 优先级（数字越大优先级越高） */
    private Integer priority;

    /** 是否启用: 0=禁用 1=启用 */
    private String enabled;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }

    public String getSupportObjId() { return supportObjId; }
    public void setSupportObjId(String supportObjId) { this.supportObjId = supportObjId; }

    public String getSupportObjType() { return supportObjType; }
    public void setSupportObjType(String supportObjType) { this.supportObjType = supportObjType; }

    public String getFilteringRule() { return filteringRule; }
    public void setFilteringRule(String filteringRule) { this.filteringRule = filteringRule; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getEnabled() { return enabled; }
    public void setEnabled(String enabled) { this.enabled = enabled; }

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

    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }

    @Override
    public String toString() {
        return "FeFileFilteringRulePO{id=" + id + ", ruleName='" + ruleName + "', supportObjType='" + supportObjType + "'}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileFilteringRulePO)) return false;
        FeFileFilteringRulePO that = (FeFileFilteringRulePO) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
