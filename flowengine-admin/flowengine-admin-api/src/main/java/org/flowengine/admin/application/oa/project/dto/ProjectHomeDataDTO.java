package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目首页数据DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectHomeDataDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目统计数据 */
    private ProjectStatisticsDTO statistics;

    /** 任务统计 */
    private TaskCountDTO taskCount;

    /** 流程统计 */
    private FlowCountDTO flowCount;

    /** 会议统计 */
    private MeetingCountDTO meetingCount;
}
