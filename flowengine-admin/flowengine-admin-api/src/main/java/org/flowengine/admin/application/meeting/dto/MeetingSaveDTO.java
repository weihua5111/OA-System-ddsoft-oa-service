package org.flowengine.admin.application.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 会议保存DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议保存DTO")
public class MeetingSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议ID(编辑时需要)")
    private String id;

    @NotBlank(message = "会议标题不能为空")
    @Schema(description = "会议标题", required = true)
    private String title;

    @NotBlank(message = "会议类型不能为空")
    @Schema(description = "会议类型", required = true)
    private String type;

    @NotNull(message = "开始时间不能为空")
    @Schema(description = "开始时间", required = true)
    private LocalDateTime beginDate;

    @NotNull(message = "结束时间不能为空")
    @Schema(description = "结束时间", required = true)
    private LocalDateTime endDate;

    @NotNull(message = "报名截止时间不能为空")
    @Schema(description = "报名截止时间", required = true)
    private LocalDateTime deadline;

    @NotBlank(message = "会议室ID不能为空")
    @Schema(description = "会议室ID", required = true)
    private String roomId;

    @NotBlank(message = "主持人ID不能为空")
    @Schema(description = "主持人ID", required = true)
    private String hostUser;

    @NotBlank(message = "记录人ID不能为空")
    @Schema(description = "记录人ID", required = true)
    private String logUser;

    @Schema(description = "发起人ID")
    private String convenor;

    @NotBlank(message = "会议内容不能为空")
    @Schema(description = "会议内容", required = true)
    private String content;

    @Schema(description = "通知文本")
    private String noticeText;

    @Schema(description = "通知类型")
    private String noticeType;

    @Schema(description = "提前多少分钟提醒")
    private Integer noticeBeforeMinutes;

    @Schema(description = "提醒次数")
    private Integer noticeTimes;

    @Schema(description = "提醒间隔")
    private Integer noticeTimeInterval;

    @Schema(description = "参与人列表")
    private List<ParticipantDTO> oaMeetingPersonList;

    @Schema(description = "参与部门列表")
    private List<DeptDTO> oaMeetingDeptList;

    @Schema(description = "议程列表")
    private List<AgendaDTO> oaMeetingAgendaList;

    @Schema(description = "附件列表")
    private List<FileDTO> dataFileList;

    @Data
    public static class ParticipantDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String userId;
        private String type;
    }

    @Data
    public static class DeptDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String deptId;
        private String type;
    }

    @Data
    public static class AgendaDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private Integer sort;
        private String title;
        private String content;
        private String reportDept;
        private String reportUser;
        private String conclusion;
    }

    @Data
    public static class FileDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String fileName;
        private String filePath;
    }
}
