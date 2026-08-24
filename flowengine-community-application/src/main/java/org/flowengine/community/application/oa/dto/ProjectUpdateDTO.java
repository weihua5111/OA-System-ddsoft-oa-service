package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目更新DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ProjectUpdateDTO(
    @NotBlank(message = "项目ID不能为空")
    String id,
    String name,
    String title,
    String type,
    LocalDateTime beginDate,
    LocalDateTime endDate,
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
