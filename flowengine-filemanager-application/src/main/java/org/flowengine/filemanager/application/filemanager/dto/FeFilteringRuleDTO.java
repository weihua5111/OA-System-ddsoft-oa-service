package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 20260603-陈伟华-文件过滤规则 DTO
 */
@Schema(description = "文件过滤规则")
public class FeFilteringRuleDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "规则ID（新增时为空）")
    private Long id;

    @Schema(description = "关联文件ID（为空表示全局规则）")
    private Long fileId;

    @Schema(description = "规则名称")
    private String ruleName;

    @Schema(description = "规则类型: 1=白名单 2=黑名单")
    private String ruleType = "1";

    @Schema(description = "权限对象ID（用户ID/角色ID/部门ID）")
    private String supportObjId;

    @Schema(description = "权限对象类型: 1=用户 2=角色 3=部门")
    private String supportObjType;

    @Schema(description = "过滤规则配置（JSON格式）")
    private Map<String, Object> ruleConfig;

    @Schema(description = "优先级（数字越大优先级越高）")
    private Integer priority = 0;

    @Schema(description = "是否启用: 0=禁用 1=启用")
    private String enabled = "1";

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    public FeFilteringRuleDTO() {}

    // Getter/Setter
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType != null ? ruleType : "1"; }

    public String getSupportObjId() { return supportObjId; }
    public void setSupportObjId(String supportObjId) { this.supportObjId = supportObjId; }

    public String getSupportObjType() { return supportObjType; }
    public void setSupportObjType(String supportObjType) { this.supportObjType = supportObjType; }

    public Map<String, Object> getRuleConfig() { return ruleConfig; }
    public void setRuleConfig(Map<String, Object> ruleConfig) { this.ruleConfig = ruleConfig; }

    public Integer getPriority() { return priority != null ? priority : 0; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getEnabled() { return enabled != null ? enabled : "1"; }
    public void setEnabled(String enabled) { this.enabled = enabled != null ? enabled : "1"; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    // ==================== 便捷方法 ====================

    /**
     * 设置允许的文件类型
     */
    public void setAllowedFileTypes(List<String> types) {
        if (this.ruleConfig == null) {
            this.ruleConfig = new java.util.HashMap<>();
        }
        this.ruleConfig.put("fileTypes", types);
    }

    /**
     * 获取允许的文件类型
     */
    @SuppressWarnings("unchecked")
    public List<String> getAllowedFileTypes() {
        if (this.ruleConfig == null) {
            return null;
        }
        return (List<String>) this.ruleConfig.get("fileTypes");
    }

    /**
     * 设置最大文件大小（字节）
     */
    public void setMaxFileSize(Long maxSize) {
        if (this.ruleConfig == null) {
            this.ruleConfig = new java.util.HashMap<>();
        }
        this.ruleConfig.put("maxSize", maxSize);
    }

    /**
     * 获取最大文件大小
     */
    public Long getMaxFileSize() {
        if (this.ruleConfig == null) {
            return null;
        }
        Object value = this.ruleConfig.get("maxSize");
        if (value == null) {
            return null;
        }
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * 设置排除的文件名模式
     */
    public void setExcludePatterns(List<String> patterns) {
        if (this.ruleConfig == null) {
            this.ruleConfig = new java.util.HashMap<>();
        }
        this.ruleConfig.put("excludeNames", patterns);
    }

    /**
     * 获取排除的文件名模式
     */
    @SuppressWarnings("unchecked")
    public List<String> getExcludePatterns() {
        if (this.ruleConfig == null) {
            return null;
        }
        return (List<String>) this.ruleConfig.get("excludeNames");
    }
}
