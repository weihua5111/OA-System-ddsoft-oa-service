package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 未读数量DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class UnreadCountDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 未读消息数量 */
    private Integer messageCount;

    /** 未读任务数量 */
    private Integer taskCount;

    /** 未读流程数量 */
    private Integer flowCount;

    /** 未读会议数量 */
    private Integer meetingCount;

    /** 总未读数量 */
    private Integer totalCount;
}
