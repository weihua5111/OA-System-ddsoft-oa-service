package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议议程VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议议程VO")
public class MeetingAgendaVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "议程ID")
    private String id;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "议程标题")
    private String title;

    @Schema(description = "议程内容")
    private String content;

    @Schema(description = "议题结论")
    private String conclusion;

    @Schema(description = "汇报部门ID")
    private Long reportDeptId;

    @Schema(description = "汇报部门名称")
    private String reportDeptName;

    @Schema(description = "汇报人ID")
    private Long reportUserId;

    @Schema(description = "汇报人名称")
    private String reportUserName;

    @Schema(description = "汇报人头像")
    private String reportUserAvatar;

    @Schema(description = "事项列表")
    private List<AgendaMatterVO> matterList;
}
