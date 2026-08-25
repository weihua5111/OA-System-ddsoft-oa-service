package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-文件复制规则 PO
 * 用于定义旧版本文件的复制规则（如：是否保留、保留位置等）
 */
@Data
@TableName("fe_file_copy_rule")
public class FeFileCopyRulePO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 规则名称 */
    private String ruleName;

    /** 规则类型：1-自动 2-手动 */
    private String ruleType;

    /** 复制模式：copy-复制 move-移动 */
    private String copyMode;

    /** 目标知识库ID */
    private Long targetLibraryId;

    /** 目标文件夹ID */
    private Long targetFolderId;

    /** 保留天数，0表示永久保留 */
    private Integer retainDays;

    /** 是否自动删除旧版本：0-否 1-是 */
    private String autoDeleteOldVersion;

    /** 状态：0-禁用 1-启用 */
    private String status;

    /** 优先级，数字越大优先级越高 */
    private Integer priority;

    /** 规则描述 */
    private String description;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    // Getter and Setter methods (for compatibility with code that doesn't use Lombok)
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }

    public String getCopyMode() { return copyMode; }
    public void setCopyMode(String copyMode) { this.copyMode = copyMode; }

    public Long getTargetLibraryId() { return targetLibraryId; }
    public void setTargetLibraryId(Long targetLibraryId) { this.targetLibraryId = targetLibraryId; }

    public Long getTargetFolderId() { return targetFolderId; }
    public void setTargetFolderId(Long targetFolderId) { this.targetFolderId = targetFolderId; }

    public Integer getRetainDays() { return retainDays; }
    public void setRetainDays(Integer retainDays) { this.retainDays = retainDays; }

    public String getAutoDeleteOldVersion() { return autoDeleteOldVersion; }
    public void setAutoDeleteOldVersion(String autoDeleteOldVersion) { this.autoDeleteOldVersion = autoDeleteOldVersion; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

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
        return "FeFileCopyRulePO{id=" + id + ", ruleName='" + ruleName + "', ruleType='" + ruleType + "'}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileCopyRulePO)) return false;
        FeFileCopyRulePO that = (FeFileCopyRulePO) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
