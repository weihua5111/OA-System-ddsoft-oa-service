package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 日历视图某一日的任务聚合（B-P2-04）
 *
 * @param date  归属日期
 * @param tasks 该日有排期/截止的任务
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCalendarVO(
        LocalDate date,
        List<OaTaskVO> tasks
) {
}