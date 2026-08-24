package org.flowengine.admin.application.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议分页查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议分页查询DTO")
public class MeetingQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码", example = "1")
    private Integer pageNo = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "会议标题")
    private String title;

    @Schema(description = "会议状态: not_started, starting, ongoing, completed")
    private String status;

    @Schema(description = "会议室ID")
    private String roomId;

    @Schema(description = "开始时间起")
    private String beginBeginDate;

    @Schema(description = "开始时间止")
    private String endBeginDate;

    @Schema(description = "搜索用户ID")
    private String searchUserId;

    @Schema(description = "搜索部门ID")
    private String searchDeptId;

    @Schema(description = "会议类型")
    private String type;

    @Schema(description = "发起人ID")
    private Long convenor;
}
