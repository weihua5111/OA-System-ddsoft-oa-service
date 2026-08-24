package org.flowengine.system.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 部门视图对象
 *
 * @author 陈伟华
 * @note 20260410-新增：部门VO
 */
@Data
public class SysDeptVo {

    private Long deptId;

    private Long parentId;

    private String ancestors;

    private String deptName;

    private Integer orderNum;

    private String leader;

    private String phone;

    private String email;

    private String status;

    private String deptCategory;

    private String tenantId;

    private String delFlag;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    private String parentName;

    private String leaderName;

    private Long[] deptIds;
}
