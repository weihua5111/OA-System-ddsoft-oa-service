package org.flowengine.domain.model.report.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 报表设计器聚合根实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportDesign {

    private Long reportId;

    @NotBlank(message = "报表名称不能为空")
    private String reportName;

    @NotBlank(message = "报表编码不能为空")
    private String reportCode;

    @NotNull(message = "报表分类不能为空")
    private Long categoryId;

    private String reportType;

    private String description;

    private String content;

    private String templatePath;

    private Long datasourceId;

    private String datasourceType;

    private String datasourceConfig;

    private String coverImage;

    private String status;

    private Boolean isPublic;

    private String permissionConfig;

    private Long viewCount;

    private LocalDateTime lastViewTime;

    private String designerVersion;

    private String extendConfig;

    private Integer sortOrder;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Boolean delFlag;

    private Long tenantId;

    public boolean hasUniqueName(String otherName) {
        return this.reportName != null && this.reportName.equals(otherName);
    }

    public boolean isPublished() {
        return "PUBLISHED".equals(this.status);
    }

    public boolean canEdit() {
        return "DRAFT".equals(this.status) || "ARCHIVED".equals(this.status);
    }
}