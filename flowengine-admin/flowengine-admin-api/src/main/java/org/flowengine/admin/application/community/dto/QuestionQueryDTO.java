package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 问题分页查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问题分页查询DTO")
public class QuestionQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关键字")
    private String keyword;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "标签")
    private String tag;

    @Schema(description = "状态:open-待回答,closed-已关闭")
    private String status;

    @Schema(description = "是否有最佳答案")
    private String hasAccepted;

    @Schema(description = "是否置顶")
    private String topFlag;

    @Schema(description = "是否加精")
    private String eliteFlag;

    @Schema(description = "审核状态:0-待审核,1-通过,2-拒绝")
    private String auditStatus;

    @Schema(description = "页码")
    private Integer pageNo = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 20;

    @Schema(description = "排序字段")
    private String orderBy = "createTime";

    @Schema(description = "排序方向:asc/desc")
    private String sortDirection = "desc";
}
