package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * 任务汇报DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@lombok.Data
public final class OaTaskReportDTO {

    /** 汇报ID */
    private String id;

    /** 任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    /** 任务阶段: 1前期 2中期 3后期 */
    private String taskStage;

    /** 汇报开始时间 */
    @NotNull(message = "汇报开始时间不能为空")
    private LocalDateTime startDate;

    /** 汇报结束时间 */
    private LocalDateTime endDate;

    /** 完成情况: 1按计划 2有延期 3已完成 */
    @NotBlank(message = "完成情况不能为空")
    private String progressType;

    /** 工作内容 */
    @NotBlank(message = "工作内容不能为空")
    @Size(max = 5000, message = "工作内容长度不能超过5000")
    private String content;

    /** 需要帮助 */
    @Size(max = 500, message = "需要帮助长度不能超过500")
    private String help;

    /** 存在问题 */
    @Size(max = 500, message = "存在问题长度不能超过500")
    private String problems;

    /** 附件列表(JSON) */
    private String attachments;

    /** 现场照片 */
    private String photo;
}
