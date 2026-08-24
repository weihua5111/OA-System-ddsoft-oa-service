package org.flowengine.admin.application.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 会议室保存DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议室保存DTO")
public class MeetingRoomSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议室ID(编辑时需要)")
    private String id;

    @NotBlank(message = "会议室名称不能为空")
    @Schema(description = "会议室名称", required = true)
    private String name;

    @Schema(description = "会议室地点")
    private String address;

    @Schema(description = "会议室类型")
    private String type;

    @Schema(description = "会议室容量")
    private Integer capacity;

    @Schema(description = "会议室设备")
    private String device;

    @Schema(description = "归属公司ID")
    private Long companyId;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "开放日(逗号分隔)")
    private String openDays;

    @Schema(description = "开始开放时间")
    private String beginOpenTime;

    @Schema(description = "结束开放时间")
    private String endOpenTime;

    @Schema(description = "排序号")
    private Integer sortNum;

    @Schema(description = "状态: 0-停用, 1-启用")
    private String status;
}
