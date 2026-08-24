package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目统计DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectStatisticsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目总数 */
    private Long totalCount;

    /** 进行中数量 */
    private Long ongoingCount;

    /** 已完成数量 */
    private Long completedCount;

    /** 暂停数量 */
    private Long suspendedCount;

    /** 已取消数量 */
    private Long cancelledCount;

    /** 本月新增数量 */
    private Long monthNewCount;

    /** 本月完成数量 */
    private Long monthCompletedCount;

    /** 即将到期数量(7天内) */
    private Long soonExpireCount;

    /** 已超时数量 */
    private Long overdueCount;
}
