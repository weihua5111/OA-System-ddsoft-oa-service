package org.flowengine.workflow.domain.model.user;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 系统用户领域模型（防腐层视角，对应 sys_user 表只读子集）
 * <p>
 * workflow 域通过防腐层端口查询用户信息（昵称、登录名等），
 * 不直接依赖 infrastructure 层的 SysUserMapper/SysUserPO。
 *
 * @author Devin
 * @date 2026-09-04
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysUser {

    /** 用户 ID */
    private Long userId;

    /** 部门 ID */
    private Long deptId;

    /** 登录账号 */
    private String userName;

    /** 昵称（显示用） */
    private String nickName;

    /** 头像文件 ID */
    private Long avatar;

    /** 邮箱 */
    private String email;

    /** 手机号 */
    private String phonenumber;

    /** 性别 */
    private String sex;

    /** 职位 ID */
    private Long postId;

    /** 职位名称 */
    private String postName;

    /** 部门名称 */
    private String departmentName;

    /** 删除标志 */
    private String delFlag;
}
