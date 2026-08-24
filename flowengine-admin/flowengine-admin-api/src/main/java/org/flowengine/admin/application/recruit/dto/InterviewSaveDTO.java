package org.flowengine.admin.application.recruit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面试安排保存/更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "面试安排保存/更新DTO")
public class InterviewSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    @Schema(description = "简历ID")
    private Long resumeId;

    @Schema(description = "求职者姓名")
    private String candidateName;

    @Schema(description = "联系电话")
    private String candidatePhone;

    @Schema(description = "求职岗位")
    private String targetPosition;

    @NotNull(message = "面试时间不能为空")
    @Schema(description = "面试时间")
    private LocalDateTime interviewTime;

    @Schema(description = "面试地点")
    private String interviewLocation;

    @NotNull(message = "面试官ID不能为空")
    @Schema(description = "面试官ID")
    private Long interviewerId;

    @Schema(description = "面试官姓名")
    private String interviewerName;

    @Schema(description = "面试官联系方式")
    private String interviewerContact;

    @NotBlank(message = "面试类型不能为空")
    @Schema(description = "面试类型（0-初试 1-复试 2-终面）")
    private String interviewType;

    @Schema(description = "面试状态（0-待面试 1-已通过 2-未通过 3-已取消）")
    private String status;

    @Schema(description = "面试结果")
    private String result;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "岗位ID")
    private Long postId;
}
