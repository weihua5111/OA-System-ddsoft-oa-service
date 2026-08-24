package org.flowengine.community.facade.dto;

import java.util.List;

/**
 * 项目创建DTO
 *
 * @author 陈伟华
 */
public record ProjectCreateDTO(
    String name,
    String title,
    String type,
    String beginDate,
    String endDate,
    String label,
    String content,
    String cover,
    Integer progress,
    String color,
    String emergency,
    String stageFlag,
    String useStageId,
    String childProjectFlag,
    String childTaskFlag,
    String commentFlag,
    String reportFlag,
    String projectTarget,
    String okrTarget,
    String leaderId,
    String leaderName,
    String leaderPhoto,
    List<MemberDTO> members
) {
}
