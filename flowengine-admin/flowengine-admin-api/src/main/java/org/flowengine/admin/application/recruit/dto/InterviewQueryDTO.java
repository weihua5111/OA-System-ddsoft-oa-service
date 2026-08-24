package org.flowengine.admin.application.recruit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 面试查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "面试查询DTO")
public class InterviewQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "简历ID")
    private Long resumeId;

    @Schema(description = "求职者姓名")
    private String candidateName;

    @Schema(description = "岗位ID")
    private Long postId;

    @Schema(description = "面试官ID")
    private Long interviewerId;

    @Schema(description = "面试类型（0-初试 1-复试 2-终面）")
    private String interviewType;

    @Schema(description = "状态（0-待面试 1-已通过 2-未通过 3-已取消）")
    private String status;

    @Schema(description = "关键词")
    private String keyword;
}
