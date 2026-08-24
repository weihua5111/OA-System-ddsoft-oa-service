package org.flowengine.application.oa.milestone.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.List;

/**
 * 里程碑创建DTO
 */
@Data
public class MilestoneCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 里程碑ID（更新时使用） */
    private String id;

    /** 里程碑编号 */
    private String milestoneNo;

    /** 里程碑名称 */
    @NotBlank(message = "里程碑名称不能为空")
    private String name;

    /** 项目ID */
    @NotBlank(message = "项目ID不能为空")
    private String projectId;

    /** 里程碑类型 */
    private String type;

    /** 重要性 */
    private String important;

    /** 备注 */
    private String remarks;

    /** 里程碑描述 */
    private String description;

    /** 状态(0-未开始 1-进行中 2-已完成 3-已取消) */
    private Integer status;

    /** 开始时间 */
    private String startTime;

    /** 截止时间 */
    private String deadline;

    /** 负责人ID */
    private String principal;

    /** 参与人ID列表 */
    private List<String> participantIds;

    /** 附件列表 */
    private List<FileCreateDTO> fileList;

    /** 标签 */
    private String label;

    /** 颜色 */
    private String color;
}

/**
 * 文件创建DTO
 */
@Data
class FileCreateDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String fileName;
    private String filePath;
}
