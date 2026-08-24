package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260408-文件库管理 DTO
 * 用于文件库(文库)的创建、更新、查询操作
 *
 * @author weihua
 */
@Schema(description = "文件库管理 DTO")
@Data
public class FeFileLibraryDTO {

    @Schema(description = "文库ID")
    private Long id;

    @NotBlank(message = "文库名称不能为空")
    @Size(min = 1, max = 100, message = "文库名称长度必须在1-100字符之间")
    @Schema(description = "文库名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String libraryName;

    @Size(max = 500, message = "文库描述长度不能超过500字符")
    @Schema(description = "文库描述")
    private String description;

    @Schema(description = "文库封面图片URL")
    private String coverUrl;

    @Schema(description = "文库图标")
    private String icon;

    @Schema(description = "文库颜色")
    private String color;

    @Schema(description = "是否公开: 0-私有, 1-公开")
    private String isPublic;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "文库类型: personal-个人, department-部门, enterprise-企业")
    private String libraryType;

    @Schema(description = "文件数量")
    private Long fileCount;

    @Schema(description = "总文件大小(字节)")
    private Long totalSize;

    @Schema(description = "允许的文件类型(逗号分隔)")
    private String allowedFileTypes;

    @Schema(description = "最大文件大小限制(字节)")
    private Long maxFileSize;

    @Schema(description = "是否启用: 0-禁用, 1-启用")
    private String status;

    @Schema(description = "创建者ID")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "备注")
    private String remark;

    public FeFileLibraryDTO() {
        this.isPublic = "0";
        this.status = "1";
        this.libraryType = "personal";
        this.sortOrder = 0;
        this.fileCount = 0L;
        this.totalSize = 0L;
    }
}
