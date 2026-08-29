package org.flowengine.system.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.xss.Xss;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.system.domain.SysUser;

import java.util.Date;

/**
 * 用户信息业务对象 sys_user
 *
 * @author Michelle.Chung
 */

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = SysUser.class, reverseConvertGenerate = false)
public class SysUserBo extends BaseEntity {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 部门ID
     */
    private Long deptId;

    /**
     * 用户账号
     */
    @Xss(message = "用户账号不能包含脚本字符")
    @NotBlank(message = "用户账号不能为空")
    @Size(min = 0, max = 30, message = "用户账号长度不能超过{max}个字符")
    private String userName;

    /**
     * 用户昵称
     */
    @Xss(message = "用户昵称不能包含脚本字符")
    @NotBlank(message = "用户昵称不能为空")
    @Size(min = 0, max = 30, message = "用户昵称长度不能超过{max}个字符")
    private String nickName;

    /**
     * 用户类型（sys_user系统用户）
     */
    private String userType;

    /**
     * 用户邮箱
     */
    @Email(message = "邮箱格式不正确")
    @Size(min = 0, max = 50, message = "邮箱长度不能超过{max}个字符")
    private String email;

    /**
     * 手机号码
     */
    private String phonenumber;

    /**
     * 用户性别（0男 1女 2未知）
     */
    private String sex;

    /**
     * 用户头像(OSS对象ID)
     */
    private Long avatar;

    /**
     * 密码
     */
    private String password;

    /**
     * 账号状态（0正常 1停用）
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 角色组
     */
    @Size(min = 1, message = "用户角色不能为空")
    private Long[] roleIds;

    /**
     * 岗位组
     */
    private Long[] postIds;

    /**
     * 数据权限 当前角色ID
     */
    private Long roleId;

    /**
     * 用户ID
     */
    private String userIds;

    /**
     * 排除不查询的用户(工作流用)
     */
    private String excludeUserIds;

    /**
     * 用户语言设置
     */
    private String locale;

    /**
     * 用户主题设置JSON
     */
    private String themeSettings;

    // ========== 新增扩展字段 ==========

    /**
     * 工号
     */
    private String employeeNo;

    /**
     * 用户级别（1-10级）
     */
    private Integer userLevel;

    /**
     * 学历
     */
    private String education;

    /**
     * 地址
     */
    private String address;

    /**
     * 身份证号
     */
    private String idCard;

    /**
     * 用户签名
     */
    private String userSignature;

    /**
     * 微信
     */
    private String wechat;

    /**
     * 入职日期
     */
    private Date entryDate;

    /**
     * 转正日期
     */
    private Date formalDate;

    /**
     * 身份证正面（OSS对象ID）
     */
    private Long idCardFront;

    /**
     * 身份证反面（OSS对象ID）
     */
    private Long idCardBack;

    /**
     * 用户类型（普通用户/部门经理/分管领导/部门负责人/公司负责人）
     */
    private String extUserType;

    /**
     * 主岗位公司部门ID
     */
    private Long mainPostDeptId;

    /**
     * 兼任岗位公司部门ID（多个用逗号分隔）
     */
    private String otherPostDeptIds;

    public SysUserBo(Long userId) {
        this.userId = userId;
    }

    public boolean isSuperAdmin() {
        return SystemConstants.SUPER_ADMIN_ID.equals(this.userId);
    }

}
