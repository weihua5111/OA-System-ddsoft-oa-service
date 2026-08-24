package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 活动创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "活动创建DTO")
public class ActivityCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "活动标题不能为空")
    @Size(max = 200, message = "活动标题长度不能超过200")
    @Schema(description = "活动标题")
    private String title;

    @Schema(description = "活动描述")
    private String description;

    @Schema(description = "报名开始时间")
    private Long registrationStartTime;

    @Schema(description = "报名结束时间")
    private Long registrationEndTime;

    @Schema(description = "活动开始时间")
    private Long activityStartTime;

    @Schema(description = "活动结束时间")
    private Long activityEndTime;

    @Schema(description = "活动地点")
    private String location;

    @Schema(description = "人数限制")
    private Integer maxParticipants;

    @Schema(description = "报名条件")
    private String joinCondition;

    @Schema(description = "奖励设置")
    private String rewardSetting;
}