package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 创建会议请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "创建会议请求DTO")
public class MeetingCreateRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "会议标题不能为空")
    @Schema(description = "会议标题", required = true)
    private String title;

    @Schema(description = "会议内容")
    private String content;

    @Schema(description = "会议类型: 1-普通会议, 2-视频会议, 3-语音会议")
    private Integer meetingType;

    @NotBlank(message = "开始时间不能为空")
    @Schema(description = "开始时间", required = true)
    private String startTime;

    @NotBlank(message = "结束时间不能为空")
    @Schema(description = "结束时间", required = true)
    private String endTime;

    @Schema(description = "会议地点")
    private String location;

    @Schema(description = "会议链接")
    private String meetingUrl;

    @Schema(description = "参会人员ID列表")
    private List<Long> participantIds;

    @Schema(description = "是否提醒: 0-否, 1-是")
    private String isRemind;

    @Schema(description = "提醒时间(分钟)")
    private Integer remindMinutes;
}
