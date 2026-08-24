package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 知识库文档查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "知识库文档查询DTO")
public class LibraryDocumentQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 10;

    @Schema(description = "知识库ID")
    private Long libraryId;

    @Schema(description = "父文档ID")
    private Long parentId;

    @Schema(description = "文档标题")
    private String title;

    @Schema(description = "文档类型")
    private String documentType;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "是否置顶")
    private String isTop;

    @Schema(description = "是否推荐")
    private String isRecommend;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;
}
