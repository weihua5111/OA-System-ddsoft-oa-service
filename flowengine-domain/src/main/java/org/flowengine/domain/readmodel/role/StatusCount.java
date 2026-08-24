package org.flowengine.domain.readmodel.role;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 角色状态统计结果 DTO
 *
 * @author 陈伟华
 * @since 2026-06-03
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
