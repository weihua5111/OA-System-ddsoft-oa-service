package org.flowengine.formanalysis.domain.model.aggregate;

import lombok.Builder;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 指标配置聚合根
 * 
 * 20260417-陈伟华-表单分析模块：指标配置聚合根
 * 支持自定义指标创建、指标公式配置、数据源绑定、权限控制
 */
@Data
@Builder
public class IndicatorConfig {

    private Long id;

    private Integer formId;

    private String formName;

    private String indicatorName;

    /**
     * 指标类型: sum/count/avg/max/min/custom
     */
    private String indicatorType;

    /**
     * 指标编码
     */
    private String indicatorCode;

    /**
     * 指标描述
     */
    private String description;

    /**
     * 指标公式 (用于自定义计算)
     */
    private String formula;

    /**
     * 数据源字段
     */
    private String dataSourceField;

    /**
     * 聚合方式: sum/count/avg/max/min
     */
    private String aggregationType;

    /**
     * 时间粒度: day/week/month/quarter/year
     */
    private String timeGranularity;

    /**
     * 预警阈值
     */
    private Double warningThreshold;

    /**
     * 预警规则: gt/lt/eq/between
     */
    private String warningRule;

    /**
     * 预警通知方式: email/sms/dingtalk/wechat
     */
    private String notifyTypes;

    /**
     * 预警状态: normal/warning/critical
     */
    private String warningStatus;

    /**
     * 是否关注
     */
    private Boolean isFollowed;

    /**
     * 关注用户ID列表 (逗号分隔)
     */
    private String followUserIds;

    /**
     * 权限类型: public/department/private
     */
    private String permissionType;

    /**
     * 可见部门ID列表 (逗号分隔)
     */
    private String visibleDeptIds;

    /**
     * 可见用户ID列表 (逗号分隔)
     */
    private String visibleUserIds;

    /**
     * 图表配置 (JSON)
     */
    private String chartConfig;

    /**
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 状态: 0-禁用 1-启用
     */
    private Integer status;

    /**
     * 分类ID
     */
    private String categoryId;

    /**
     * 分类名称
     */
    private String categoryName;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    /**
     * 计算预警状态
     */
    public String calculateWarningStatus(Double currentValue) {
        if (this.warningThreshold == null || this.warningRule == null) {
            return "normal";
        }
        return switch (this.warningRule) {
            case "gt" -> currentValue > this.warningThreshold ? "warning" : "normal";
            case "lt" -> currentValue < this.warningThreshold ? "warning" : "normal";
            case "eq" -> Math.abs(currentValue - this.warningThreshold) < 0.01 ? "warning" : "normal";
            case "between" -> {
                String[] parts = this.warningThreshold.toString().split(",");
                if (parts.length == 2) {
                    double min = Double.parseDouble(parts[0]);
                    double max = Double.parseDouble(parts[1]);
                    yield currentValue >= min && currentValue <= max ? "warning" : "normal";
                }
                yield "normal";
            }
            default -> "normal";
        };
    }

    /**
     * 添加关注用户
     */
    public void addFollowUser(String userId) {
        if (this.followUserIds == null) {
            this.followUserIds = userId;
        } else if (!this.followUserIds.contains(userId)) {
            this.followUserIds += "," + userId;
        }
        this.isFollowed = true;
    }

    /**
     * 移除关注用户
     */
    public void removeFollowUser(String userId) {
        if (this.followUserIds != null) {
            this.followUserIds = this.followUserIds.replace("," + userId, "")
                    .replace(userId + ",", "")
                    .replace(userId, "");
            this.isFollowed = !this.followUserIds.isEmpty();
        }
    }

    /**
     * 检查用户是否有访问权限
     */
    public boolean hasAccess(String userId, List<Long> deptIds) {
        if (this.permissionType == null || "public".equals(this.permissionType)) {
            return true;
        }
        if ("private".equals(this.permissionType)) {
            return this.visibleUserIds != null && this.visibleUserIds.contains(userId);
        }
        if ("department".equals(this.permissionType)) {
            if (this.visibleUserIds != null && this.visibleUserIds.contains(userId)) {
                return true;
            }
            if (this.visibleDeptIds != null && deptIds != null) {
                for (Long deptId : deptIds) {
                    if (this.visibleDeptIds.contains(deptId.toString())) {
                        return true;
                    }
                }
            }
            return false;
        }
        return false;
    }
}