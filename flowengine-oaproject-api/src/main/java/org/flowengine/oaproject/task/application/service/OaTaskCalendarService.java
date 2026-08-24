package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskCalendarVO;

import java.time.LocalDate;
import java.util.List;

/**
 * 日历视图服务（B-P2-04）：按日聚合任务排期。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskCalendarService {

    /**
     * 按日期范围聚合任务。
     *
     * @param projectId 项目过滤（可空）
     * @param ownerId   负责人过滤（可空）
     * @param startDate 区间起始（含）
     * @param endDate   区间结束（含）
     * @return 每日任务分组（仅返回存在任务的日期）
     */
    List<OaTaskCalendarVO> calendar(Long projectId, Long ownerId,
                                    LocalDate startDate, LocalDate endDate);
}