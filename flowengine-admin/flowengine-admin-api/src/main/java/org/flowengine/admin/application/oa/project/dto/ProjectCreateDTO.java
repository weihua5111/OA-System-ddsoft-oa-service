package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;

/**
 * 项目创建/更新DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目名称 */
    @NotBlank(message = "项目名称不能为空")
    private String name;

    /** 项目描述 */
    private String description;

    /** 项目类型 */
    private String type;

    /** 项目标签 */
    private String label;

    /** 项目颜色 */
    private String color;

    /** 负责人ID */
    private String principal;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 父项目ID */
    private String parentId;
}
