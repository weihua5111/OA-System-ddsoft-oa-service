package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 会议纪要VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议纪要VO")
public class MeetingMinutesVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "纪要ID")
    private String id;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "纪要标题")
    private String title;

    @Schema(description = "纪要内容")
    private String content;

    @Schema(description = "特别备注")
    private String memo;

    @Schema(description = "通知文本")
    private String noticeText;

    @Schema(description = "通知类型")
    private String noticeType;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "创建人ID")
    private Long createById;

    @Schema(description = "创建人名称")
    private String createByName;

    @Schema(description = "附件列表")
    private List<FileVO> dataFileList;

    @Schema(description = "抄送人列表")
    private List<PersonVO> personList;

    @Schema(description = "议程详情列表")
    private List<AgendaDetailVO> agendaDetailsList;

    @Data
    public static class FileVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String fileName;
        private String filePath;
        private String url;
    }

    @Data
    public static class PersonVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long userId;
        private String userName;
        private String avatar;
    }

    @Data
    public static class AgendaDetailVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String minutesId;
        private String title;
        private String content;
        private Long reportDeptId;
        private String reportDeptName;
        private Long reportUserId;
        private String reportUserName;
        private String reportUserAvatar;
        private String conclusion;
        private List<AgendaMatterVO> matterList;
    }
}
