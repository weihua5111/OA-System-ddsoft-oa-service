package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String projectId;

    /** 阶段ID */
    private String stageId;

    /** 任务状态 */
    private String status;

    /** 负责人ID */
    private String executorId;

    /** 关键词搜索 */
    private String keyword;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 10;
}
