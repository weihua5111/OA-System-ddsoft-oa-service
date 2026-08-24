package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 项目查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "项目查询DTO")
public class ProjectQueryDTO {
    @Schema(description = "关键词搜索") private String keyword;
    @Schema(description = "项目状态") private String status;
    @Schema(description = "开始日期") private String beginDate;
    @Schema(description = "负责人ID") private String leaderId;
    @Schema(description = "分类ID") private String categoryId;
    @Schema(description = "标签") private String tag;
    @Schema(description = "页码") private int pageNo;
    @Schema(description = "每页大小") private int pageSize;

    public ProjectQueryDTO(String keyword, String status, String beginDate, String leaderId,
                          String categoryId, String tag, int pageNo, int pageSize) {
        this.keyword = keyword;
        this.status = status;
        this.beginDate = beginDate;
        this.leaderId = leaderId;
        this.categoryId = categoryId;
        this.tag = tag;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }
}