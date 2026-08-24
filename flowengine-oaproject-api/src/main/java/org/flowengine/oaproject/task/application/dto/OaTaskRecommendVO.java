package org.flowengine.oaproject.task.application.dto;

/**
 * 智能分配推荐候选视图（B-P3-03）
 *
 * @param userId      用户ID
 * @param userName    用户姓名
 * @param matchTags   命中的技能
 * @param matchCount  技能命中数
 * @param activeLoad  当前活跃在办任务数（抢单/在办）
 * @param score       综合分（命中多、负载低则高）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskRecommendVO(
        Long userId,
        String userName,
        String matchTags,
        int matchCount,
        long activeLoad,
        double score
) {
}