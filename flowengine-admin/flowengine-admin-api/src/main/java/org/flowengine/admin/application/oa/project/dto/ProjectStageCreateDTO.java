package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;

/**
 * 项目阶段创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectStageCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    @NotBlank(message = "项目ID不能为空")
    private String projectId;

    /** 阶段名称 */
    @NotBlank(message = "阶段名称不能为空")
    private String name;

    /** 阶段描述 */
    private String description;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 排序 */
    private Integer sort;
}
