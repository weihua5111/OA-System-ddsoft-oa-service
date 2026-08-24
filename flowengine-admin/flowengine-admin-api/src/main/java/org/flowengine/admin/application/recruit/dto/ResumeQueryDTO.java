package org.flowengine.admin.application.recruit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 简历查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "简历查询DTO")
public class ResumeQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "姓名")
    private String name;

    @Schema(description = "联系电话")
    private String phone;

    @Schema(description = "求职岗位ID")
    private Long targetPostId;

    @Schema(description = "审核状态（0-待审核 1-通过 2-未通过）")
    private String auditStatus;

    @Schema(description = "投递开始时间")
    private String applyTimeStart;

    @Schema(description = "投递结束时间")
    private String applyTimeEnd;

    @Schema(description = "关键词")
    private String keyword;
}
