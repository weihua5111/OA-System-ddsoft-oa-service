package org.flowengine.community.facade.dto;

import java.util.List;

/**
 * 项目详情DTO
 *
 * @author 陈伟华
 */
public record ProjectDetailDTO(
    String id,
    String projectNo,
    String name,
    String title,
    String type,
    String status,
    String beginDate,
    String endDate,
    String label,
    String content,
    String cover,
    Integer progress,
    String color,
    String emergency,
    String stageFlag,
    String commentFlag,
    String reportFlag,
    String lockFlag,
    String leaderId,
    String leaderName,
    String leaderPhoto,
    Integer memberCount,
    Integer taskCount,
    String projectTarget,
    String okrTarget,
    String createTime,
    List<MemberDTO> members,
    List<StageDTO> stages,
    MilestoneDTO latestMilestone,
    boolean isLiked
) {
}
