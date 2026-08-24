package org.flowengine.workflow.infrastructure.sys.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 与 RuoYi sys_user 对齐的最小字段，供兼容层查询登录名与用户资料。
 */
@Data
@TableName("sys_user")
public class SysUserPO {

    @TableId(value = "user_id", type = IdType.ASSIGN_ID)
    private Long userId;

    private Long deptId;

    /** 登录账号 */
    private String userName;

    /** 昵称（显示用） */
    private String nickName;

    /** 头像（文件ID） */
    private Long avatar;

    /** 邮箱 */
    private String email;

    /** 手机号 */
    private String phonenumber;

    /** 性别 */
    private String sex;

    /** 职位ID */
    private Long postId;

    /** 职位名称 */
    private String postName;

    /** 部门名称（直接字段） */
    private String departmentName;

    private String delFlag;
}
