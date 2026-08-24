package org.flowengine.domain.readmodel.user;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 部门用户统计结果 DTO
 *
 * @author 陈伟华
 * @since 2026-06-03
 */
@Data
@Accessors(chain = true)
public class DeptUserCount {

    /**
     * 部门ID
     */
    private Long deptId;

    /**
     * 用户数量
     */
    private Long userCount;
}
