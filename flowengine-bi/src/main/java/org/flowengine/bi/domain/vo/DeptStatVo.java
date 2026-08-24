package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 部门统计数据VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class DeptStatVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 数量 */
    private Long count;

    /** 占比(%) */
    private Double percentage;
}
