package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 看板列创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class KanbanColumnCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String projectId;

    /** 列名称 */
    private String name;

    /** 列类型 */
    private String type;

    /** 排序 */
    private Integer sort;
}
