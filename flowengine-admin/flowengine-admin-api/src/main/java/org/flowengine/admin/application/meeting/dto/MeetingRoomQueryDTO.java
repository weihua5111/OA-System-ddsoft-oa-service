package org.flowengine.admin.application.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 会议室查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议室查询DTO")
public class MeetingRoomQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码", example = "1")
    private Integer pageNo = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "会议室名称")
    private String name;

    @Schema(description = "会议室设备")
    private String device;

    @Schema(description = "归属公司ID")
    private Long companyId;

    @Schema(description = "容量")
    private Integer capacity;

    @Schema(description = "会议室类型")
    private String type;

    @Schema(description = "状态")
    private String status;
}
