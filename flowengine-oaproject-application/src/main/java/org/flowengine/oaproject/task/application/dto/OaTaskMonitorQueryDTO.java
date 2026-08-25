package org.flowengine.oaproject.task.application.dto;

/**
 * 上级监控查询入参（B-P2-02）
 *
 * @param keyword  关键字（标题/流水号）
 * @param deptId   部门范围
 * @param memberId 成员范围（负责人）
 * @param status   状态（可空=全部）
 * @param riskOnly 仅看存在风险的任务 1是/0否
 * @param pageNo   页码
 * @param pageSize 页大小
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskMonitorQueryDTO(
        String keyword,
        Long deptId,
        Long memberId,
        Integer status,
        Integer riskOnly,
        long pageNo,
        long pageSize
) {
}