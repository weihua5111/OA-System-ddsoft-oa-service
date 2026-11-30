package org.flowengine.domain.readmodel.dept;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 部门状态统计结果 DTO
 *
 */
@Data
@Accessors(chain = true)
public class StatusCount {

    /**
     * 状态值
     */
    private String status;

    /**
     * 数量
     */
    private Long count;
}
