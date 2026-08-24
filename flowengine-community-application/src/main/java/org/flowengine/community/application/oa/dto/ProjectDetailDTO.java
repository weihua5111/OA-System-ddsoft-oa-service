package org.flowengine.community.application.oa.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目详情DTO(包含成员、阶段等信息)
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ProjectDetailDTO(
    String id,
    String projectNo,
    String name,
    String title,
    String type,
    String status,
    LocalDateTime beginDate,
    LocalDateTime endDate,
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
