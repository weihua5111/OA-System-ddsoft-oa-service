package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 知识库查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "知识库查询DTO")
public class LibraryQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 10;

    @Schema(description = "知识库名称")
    private String libraryName;

    @Schema(description = "知识库编码")
    private String libraryCode;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "状态：draft-草稿，published-已发布，offline-已下架")
    private String status;

    @Schema(description = "访问权限")
    private String accessLevel;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;
}
