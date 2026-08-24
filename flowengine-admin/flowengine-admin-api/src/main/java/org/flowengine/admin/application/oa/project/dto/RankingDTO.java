package org.flowengine.admin.application.oa.project.dto;

/**
 * 排行榜条目DTO (JDK 25 record)
 * 使用record定义不可变数据传输对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record RankingDTO(
        /** 排名 */
        Integer rank,
        /** 用户ID */
        Long userId,
        /** 用户名称 */
        String userName,
        /** 部门名称 */
        String deptName,
        /** 用户头像 */
        String avatar,
        /** 分数 */
        Integer score,
        /** 任务数量 */
        Integer taskCount,
        /** 描述 */
        String description
) {
    /**
     * 创建排行榜条目
     */
    public static RankingDTO of(Integer rank, Long userId, String userName, String deptName,
                                String avatar, Integer score, Integer taskCount, String description) {
        return new RankingDTO(rank, userId, userName, deptName, avatar, score, taskCount, description);
    }
}
