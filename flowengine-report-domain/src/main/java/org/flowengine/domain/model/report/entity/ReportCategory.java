package org.flowengine.domain.model.report.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/**
 * 报表分类实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportCategory {

    private Long categoryId;

    @NotBlank(message = "分类名称不能为空")
    private String categoryName;

    private String categoryCode;

    private Long parentId;

    private String icon;

    private String description;

    private Integer sortOrder;

    private Integer level;

    private String treePath;

    private Boolean isLeaf;

    private String status;

    private Integer reportCount;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Boolean delFlag;

    private Long tenantId;

    public boolean isRootCategory() {
        return parentId == null || parentId == 0;
    }

    public int getDepth() {
        if (treePath == null || treePath.isEmpty()) {
            return 0;
        }
        return treePath.split("/").length - 1;
    }
}