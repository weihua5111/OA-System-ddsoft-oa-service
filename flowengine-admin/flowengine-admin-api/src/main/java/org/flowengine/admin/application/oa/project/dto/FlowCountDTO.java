package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 流程统计DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class FlowCountDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 待办数量 */
    private Integer todoCount;

    /** 已完成数量 */
    private Integer doneCount;

    /** 抄送数量 */
    private Integer ccCount;

    /** 发起数量 */
    private Integer startCount;

    /** 总数量 */
    private Integer totalCount;
}
