package org.flowengine.system.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.system.domain.vo.SysRoleVo;

/**
 * 用户视图对象
 *
 * @author 陈伟华
 * @note 20260410-新增：用户VO
 */
@Data
public class SysUserVo {

    private Long userId;

    private String userName;

    private String nickName;

    private String email;

    private String phonenumber;

    private String sex;

    private String userType;

    private String avatar;

    private String password;

    private String status;

    private Long deptId;

    private String deptName;

    private Long[] roleIds;

    private Long[] postIds;

    private String tenantId;

    private String delFlag;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    private List<Long> roleIdsList;

    private List<Long> postIdsList;

    private Integer deptSort;

    private String parentId;

    private String ancestors;

    private String loginIp;

    private LocalDateTime loginDate;

    private List<SysRoleVo> roles;
}
