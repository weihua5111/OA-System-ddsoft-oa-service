package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 会议统计DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MeetingCountDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 待参加会议数量 */
    private Integer upcomingCount;

    /** 已结束会议数量 */
    private Integer completedCount;

    /** 我发起的会议数量 */
    private Integer myMeetingCount;

    /** 我参与的会议数量 */
    private Integer participatedCount;

    /** 总数量 */
    private Integer totalCount;
}
