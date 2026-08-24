package org.flowengine.system.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 角色视图对象
 *
 * @author 陈伟华
 * @note 20260410-新增：角色VO
 */
@Data
public class SysRoleVo {

    private Long roleId;

    private String roleName;

    private String roleKey;

    private Integer roleSort;

    private String dataScope;

    private Boolean menuCheckStrictly;

    private Boolean deptCheckStrictly;

    private String status;

    private String tenantId;

    private String delFlag;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    private Long[] menuIds;

    private Long[] deptIds;

    private Integer userNum;
}
