package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ProjectCreateDTO(
    @NotBlank(message = "项目名称不能为空")
    String name,
    String title,
    String type,
    @NotNull(message = "项目开始时间不能为空")
    LocalDateTime beginDate,
    @NotNull(message = "项目结束时间不能为空")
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
