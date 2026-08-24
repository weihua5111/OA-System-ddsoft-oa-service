package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 项目详情DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectDetailDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String id;

    /** 项目编号 */
    private String projectNo;

    /** 项目名称 */
    private String name;

    /** 项目类型 */
    private String type;

    /** 项目描述 */
    private String description;

    /** 项目状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 负责人ID */
    private String principal;

    /** 负责人名称 */
    private String principalName;

    /** 负责人头像 */
    private String principalImage;

    /** 项目标签 */
    private String label;

    /** 项目颜色 */
    private String color;

    /** 项目进度 */
    private Integer progress;

    /** 是否收藏 */
    private String favorites;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private String createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private String updateTime;

    /** 里程碑数量 */
    private Integer milestoneCount;

    /** 已完成里程碑数量 */
    private Integer completedMilestoneCount;

    /** 任务数量 */
    private Integer taskCount;

    /** 成员数量 */
    private Integer memberCount;

    /** 成员列表 */
    private List<ProjectMemberDTO> members;

    /** 里程碑列表 */
    private List<MilestoneItemDTO> milestones;
}
