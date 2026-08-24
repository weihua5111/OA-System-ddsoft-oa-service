package org.flowengine.oaproject.task.application.service;

import java.util.List;

/**
 * 甘特批量排程服务（B-P2-06）——批量平移任务工期
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskScheduleService {

    /**
     * 批量平移工期。
     *
     * @param taskIds   待平移任务ID列表
     * @param shiftDays 平移天数（正=顺延，负=提前）
     * @param operatorId 操作人
     * @param operatorName 操作人姓名
     * @return 实际更新任务数
     */
    int batchSchedule(List<Long> taskIds, int shiftDays, Long operatorId, String operatorName);
}