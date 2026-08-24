package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 资源负载视图对象（B-P2-05，按成员聚合，供热力图）
 *
 * @param memberId      成员ID
 * @param memberName    成员姓名
 * @param activeCount   活跃任务数（进行中/待开始/待提交/待验收）
 * @param sumEstHours   预计工时合计
 * @param sumActualHours 实际工时合计
 * @param detail        成员每日负载明细（可选）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskLoadVO(
        Long memberId,
        String memberName,
        Integer activeCount,
        Integer sumEstHours,
        Integer sumActualHours,
        List<OaTaskLoadDailyVO> detail
) {

    /**
     * 成员某日负载（B-P2-05 资源直方图数据源）
     */
    public record OaTaskLoadDailyVO(
            LocalDate date,
            Integer hours
    ) {
    }
}