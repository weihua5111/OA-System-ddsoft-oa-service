package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 面板数据项DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class PanelItemDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

    /** 项目图标 */
    private String icon;

    /** 项目颜色 */
    private String color;

    /** 项目描述 */
    private String description;

    /** 项目状态 */
    private Integer status;

    /** 负责人名称 */
    private String leaderName;

    /** 进度 */
    private Integer progress;

    /** 任务数量 */
    private Integer taskCount;

    /** 完成率 */
    private Double completionRate;
}
