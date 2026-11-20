package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 会议详情VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议详情VO")
public class MeetingDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议ID")
    private String id;

    @Schema(description = "会议标题")
    private String title;

    @Schema(description = "会议类型")
    private String type;

    @Schema(description = "会议类型名称")
    private String typeName;

    @Schema(description = "会议状态")
    private String status;

    @Schema(description = "会议状态(中文)")
    private String statusText;

    @Schema(description = "开始时间")
    private LocalDateTime beginDate;

    @Schema(description = "结束时间")
    private LocalDateTime endDate;

    @Schema(description = "报名截止时间")
    private LocalDateTime deadline;

    @Schema(description = "会议内容")
    private String content;

    @Schema(description = "通知文本")
    private String noticeText;

    @Schema(description = "通知类型")
    private String noticeType;

    @Schema(description = "提前多少分钟提醒")
    private Integer noticeBeforeMinutes;

    @Schema(description = "提醒次数")
    private Integer noticeTimes;

    @Schema(description = "提醒间隔(分钟)")
    private Integer noticeTimeInterval;

    @Schema(description = "会议室ID")
    private String roomId;

    @Schema(description = "会议室")
    private MeetingRoomVO room;

    @Schema(description = "主持人ID")
    private Long hostUserId;

    @Schema(description = "主持人")
    private UserVO hostUser;

    @Schema(description = "记录人ID")
    private Long logUserId;

    @Schema(description = "记录人")
    private UserVO logUser;

    @Schema(description = "发起人ID")
    private Long convenor;

    @Schema(description = "发起人")
    private UserVO publisher;

    @Schema(description = "参与人数")
    private Integer userCount;

    @Schema(description = "报名标识: 0-不参加, 1-参加")
    private String joinFlag;

    @Schema(description = "签到标识: 0-未签到, 1-已签到")
    private String signFlag;

    @Schema(description = "会议时长(分钟)")
    private Integer duration;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "创建人")
    private UserVO createBy;

    @Schema(description = "参与人列表")
    private List<MeetingPersonVO> oaMeetingPersonList;

    @Schema(description = "参与部门列表")
    private List<MeetingDeptVO> oaMeetingDeptList;

    @Schema(description = "议程列表")
    private List<MeetingAgendaVO> oaMeetingAgendaList;

    @Schema(description = "附件列表")
    private List<FileVO> dataFileList;

    @Schema(description = "会议纪要列表")
    private List<MeetingMinutesVO> meetingMinutesList;

    @Data
    public static class UserVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long userId;
        /** 与 userId 同值，兼容前端既有 UserInfo.id 约定 */
        private Long id;
        private String userName;
        private String nickName;
        private String avatar;
        /** 展示名（昵称优先，回落到登录名），前端表格统一取这个字段 */
        private String name;
        /** 所属部门名称 */
        private String officeName;
        /** 联系方式 */
        private String mobile;
    }

    @Data
    public static class MeetingRoomVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String name;
        private String address;
        private Integer capacity;
    }

    @Data
    public static class MeetingPersonVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String meetingId;
        private Long userId;
        private UserVO user;
        private String type;
        private String joinFlag;
        private String signFlag;
        private LocalDateTime signDate;
        private Integer readFlag;
        private String memo;
    }

    @Data
    public static class MeetingDeptVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String meetingId;
        private Long deptId;
        private DeptVO dept;
        private String type;
        private Integer joinCount;
        private Integer leaveCount;
        private Integer readFlag;
        private String memo;
    }

    @Data
    public static class DeptVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String name;
        private String title;
    }

    @Data
    public static class MeetingAgendaVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String meetingId;
        private Integer sort;
        private String title;
        private String content;
        private String conclusion;
        private Long reportDeptId;
        private DeptVO reportDept;
        private Long reportUserId;
        private UserVO reportUser;
        private List<AgendaMatterVO> matterList;
    }

    @Data
    public static class AgendaMatterVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String agendaId;
        private String name;
        private String content;
        private LocalDateTime deadline;
        private List<UserVO> personList;
    }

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
    public static class MeetingMinutesVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String meetingId;
        private String title;
        private String content;
        private String memo;
        private String noticeText;
        private String noticeType;
        private LocalDateTime createTime;
        private UserVO createBy;
        private List<FileVO> dataFileList;
    }
}
