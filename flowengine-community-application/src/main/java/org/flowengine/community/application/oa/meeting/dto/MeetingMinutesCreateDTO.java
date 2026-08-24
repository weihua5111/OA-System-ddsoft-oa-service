package org.flowengine.community.application.oa.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议纪要创建/编辑命令
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "会议纪要创建/编辑命令")
public class MeetingMinutesCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "纪要ID(更新时传入)")
    private String id;

    @NotBlank(message = "会议ID不能为空")
    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "纪要标题")
    private String title;

    @Schema(description = "纪要内容")
    private String content;

    @Schema(description = "参与人ID列表(JSON)")
    private String attenderIds;

    @Schema(description = "参与人名称列表(JSON)")
    private String attenderNames;

    @Schema(description = "会议纪要文件(JSON)")
    private String minutesFile;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "参与人列表(复杂对象，创建时转换为JSON)")
    private List<?> personList;

    @Schema(description = "附件列表(复杂对象，创建时转换为JSON)")
    private List<?> dataFileList;

    @Schema(description = "通知内容")
    private String noticeText;

    @Schema(description = "通知类型")
    private String noticeType;
}