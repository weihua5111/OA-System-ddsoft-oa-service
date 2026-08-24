package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 电子书查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "电子书查询DTO")
public class EbookQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 10;

    @Schema(description = "电子书名称")
    private String ebookName;

    @Schema(description = "电子书编码")
    private String ebookCode;

    @Schema(description = "作者")
    private String author;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "状态：draft-草稿，published-已发布，offline-已下架")
    private String status;

    @Schema(description = "访问权限")
    private String accessLevel;

    @Schema(description = "是否免费")
    private Integer isFree;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;
}
