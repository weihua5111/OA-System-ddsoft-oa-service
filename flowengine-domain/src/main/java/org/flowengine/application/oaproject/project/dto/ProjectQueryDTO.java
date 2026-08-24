package org.flowengine.application.oaproject.project.dto;

import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 项目查询DTO
 *
 * @author 陈伟华
 */
@Data
public class ProjectQueryDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目名称 */
    private String projectName;

    /** 项目状态 */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间开始 */
    private LocalDateTime createTimeStart;

    /** 创建时间结束 */
    private LocalDateTime createTimeEnd;
}
