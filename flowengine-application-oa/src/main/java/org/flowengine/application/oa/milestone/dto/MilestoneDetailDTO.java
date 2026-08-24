package org.flowengine.application.oa.milestone.dto;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * 里程碑详情DTO
 */
@Data
public class MilestoneDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 里程碑ID */
    private String id;

    /** 里程碑编号 */
    private String milestoneNo;

    /** 里程碑名称 */
    private String name;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

    /** 里程碑类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 重要性 */
    private String important;

    /** 备注 */
    private String remarks;

    /** 里程碑描述 */
    private String description;

    /** 状态(0-未开始 1-进行中 2-已完成 3-已取消) */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 开始时间 */
    private String startTime;

    /** 截止时间 */
    private String deadline;

    /** 完成时间 */
    private String finishTime;

    /** 负责人ID */
    private String principal;

    /** 负责人姓名 */
    private String principalName;

    /** 负责人头像 */
    private String principalImage;

    /** 负责人部门 */
    private String principalDept;

    /** 负责人岗位 */
    private String principalPost;

    /** 参与人列表 */
    private List<MilestoneDetailMemberDTO> participantList;

    /** 附件列表 */
    private List<MilestoneDetailFileDTO> fileList;

    /** 标签 */
    private String label;

    /** 颜色 */
    private String color;

    /** 收藏标记 */
    private String favorites;

    /** 订阅标记 */
    private String subscribe;

    /** 任务数量 */
    private Integer taskCount;

    /** 已完成任务数量 */
    private Integer completedTaskCount;

    /** 里程碑进度(百分比) */
    private Integer progress;

    /** 创建人 */
    private String createBy;

    /** 创建人姓名 */
    private String createByName;

    /** 创建时间 */
    private String createTime;

    /** 更新时间 */
    private String updateTime;
}
