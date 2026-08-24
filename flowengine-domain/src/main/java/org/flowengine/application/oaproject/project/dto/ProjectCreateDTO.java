package org.flowengine.application.oaproject.project.dto;

import lombok.Data;
import java.io.Serial;
import java.io.Serializable;

/**
 * 项目创建DTO
 *
 * @author 陈伟华
 */
@Data
public class ProjectCreateDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目名称 */
    private String projectName;

    /** 项目描述 */
    private String description;

    /** 项目负责人 */
    private String leader;

    /** 联系电话 */
    private String phone;

    /** 起始日期 */
    private String startDate;

    /** 结束日期 */
    private String endDate;

    /** 租户ID */
    private String tenantId;
}
