package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 项目详情DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "项目详情DTO")
public class ProjectDetailDTO {
    @Schema(description = "项目ID") private String id;
    @Schema(description = "项目名称") private String name;
    @Schema(description = "项目描述") private String description;
    @Schema(description = "项目状态") private String status;
    @Schema(description = "负责人ID") private String leaderId;
    @Schema(description = "负责人名称") private String leaderName;
    @Schema(description = "开始日期") private String beginDate;
    @Schema(description = "结束日期") private String endDate;
    @Schema(description = "成员列表") private java.util.List<MemberDTO> members;
    @Schema(description = "阶段列表") private java.util.List<StageDTO> stages;
}