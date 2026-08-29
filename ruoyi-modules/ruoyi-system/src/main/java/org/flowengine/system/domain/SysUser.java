package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.tenant.core.TenantEntity;

import java.util.Date;

/**
 * 用户对象 sys_user
 *
 * @author 陈伟华
 */

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
public class SysUser extends TenantEntity {

    /**
     * 用户ID
     */
    @TableId(value = "user_id")
    private Long userId;

    /**
     * 部门ID
     */
    private Long deptId;

    /**
     * 用户账号
     */
    private String userName;

    /**
     * 用户昵称
     */
    private String nickName;

    /**
     * 用户类型（sys_user系统用户）
     */
    private String userType;

    /**
     * 用户邮箱
     */
    private String email;

    /**
     * 手机号码
     */
    private String phonenumber;

    /**
     * 用户性别
     */
    private String sex;

    /**
     * 用户头像
     */
    private Long avatar;

    /**
     * 密码
     */
    @TableField(
        insertStrategy = FieldStrategy.NOT_EMPTY,
        updateStrategy = FieldStrategy.NOT_EMPTY,
        whereStrategy = FieldStrategy.NOT_EMPTY
    )
    private String password;

    /**
     * 账号状态（0正常 1停用）
     */
    private String status;

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;

    /**
     * 最后登录IP
     */
    private String loginIp;

    /**
     * 最后登录时间
     */
    private Date loginDate;

    /**
     * 备注
     */
    private String remark;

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

    public SysUser(Long userId) {
        this.userId = userId;
    }

    public boolean isSuperAdmin() {
        return SystemConstants.SUPER_ADMIN_ID.equals(this.userId);
    }

}
