package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务创建/更新DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@lombok.Data
public final class OaTaskFullDTO {

    /** 任务ID(更新时必填) */
    private String id;

    /** 任务标题 */
    @NotBlank(message = "任务标题不能为空")
    @Size(max = 200, message = "任务标题长度不能超过200")
    private String title;

    /** 任务描述 */
    private String comment;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String memo;

    /** 优先级: 1-5 */
    private Integer priority;

    /** 紧急程度: normal/urgent/critical */
    private String emergenry;

    /** 任务类型: normal/urgent/project */
    private String type;

    /** 工时(小时) */
    private Integer workHour;

    /** 计划开始时间 */
    private LocalDateTime startDate;

    /** 截止时间 */
    private LocalDateTime deadline;

    /** 负责人ID */
    private String executorId;

    /** 负责人名称 */
    private String executorName;

    /** 负责人头像 */
    private String executorPhoto;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

    /** 阶段ID */
    private String projectStageId;

    /** 阶段名称 */
    private String projectStageName;

    /** 父任务ID */
    private String parentId;

    /** 清单ID */
    private String nodeId;

    /** 清单名称 */
    private String nodeName;

    /** 标签 */
    @Size(max = 200, message = "标签长度不能超过200")
    private String label;

    /** 标题颜色 */
    private String color;

    /** 是否开启评论: 0否 1是 */
    private Integer commentType;

    /** 是否限期任务: 0否 1是 */
    private Integer isTask;

    /** 进度(0-100) */
    private Integer progress;

    /** 地址 */
    private String address;

    /** 经度 */
    private String lng;

    /** 纬度 */
    private String lat;

    /** 提醒类型 */
    private String remind;

    /** 提醒详细信息 */
    private String remindInfo;

    /** 协作人列表 */
    private List<WorkerDTO> workers;

    /** 检查清单列表 */
    private List<CheckItemDTO> checkItems;

    @lombok.Data
    public static class WorkerDTO {
        private String userId;
        private String userName;
        private String userPhoto;
        private String deptId;
        private String deptName;
        private String workerType;
    }

    @lombok.Data
    public static class CheckItemDTO {
        private String content;
        private Integer sort;
    }
}
