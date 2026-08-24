package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 作品集分页查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "作品集分页查询DTO")
public class CollectedWorksQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关键字")
    private String keyword;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "状态:draft-草稿,published-已发布")
    private String status;

    @Schema(description = "是否公开:0-私有,1-公开")
    private String isPublic;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "页码")
    private Integer pageNo = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 20;

    @Schema(description = "排序字段")
    private String orderBy = "createTime";

    @Schema(description = "排序方向:asc/desc")
    private String sortDirection = "desc";
}
