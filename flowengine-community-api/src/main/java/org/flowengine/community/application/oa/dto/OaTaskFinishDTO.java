package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务完成 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "任务完成DTO")
public class OaTaskFinishDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "完成说明")
    private String description;

    @Schema(description = "完成时间")
    private java.time.LocalDateTime finishTime;

    @Schema(description = "是否完成")
    private Integer isFinish;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "位置信息")
    private String locInfos;

    @Schema(description = "经度")
    private Double lng;

    @Schema(description = "纬度")
    private Double lat;

    @Schema(description = "位置标题")
    private String locTitle;

    @Schema(description = "位置详情")
    private String locDetail;

    @Schema(description = "附件列表")
    private String attachments;

    @Schema(description = "审核内容")
    private String auditContent;

    @Schema(description = "效率评分")
    private Double effPoint;

    @Schema(description = "质量评分")
    private Double qltyPoint;

    @Schema(description = "总分")
    private Double totalPoint;
}