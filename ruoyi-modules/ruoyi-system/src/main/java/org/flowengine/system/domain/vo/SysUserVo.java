package org.flowengine.system.domain.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.flowengine.common.sensitive.annotation.Sensitive;
import org.flowengine.common.sensitive.core.SensitiveStrategy;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.system.domain.SysUser;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;
import java.util.List;


/**
 * 用户信息视图对象 sys_user
 *
 * @author Michelle.Chung
 */
@Data
@AutoMapper(target = SysUser.class)
public class SysUserVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 租户ID
     */
    private String tenantId;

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
    @Sensitive(strategy = SensitiveStrategy.EMAIL, perms = "system:user:edit")
    private String email;

    /**
     * 手机号码
     */
    @Sensitive(strategy = SensitiveStrategy.PHONE, perms = "system:user:edit")
    private String phonenumber;

    /**
     * 用户性别（0男 1女 2未知）
     */
    private String sex;

    /**
     * 头像地址
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL)
    private Long avatar;

    /**
     * 密码
     */
    @JsonIgnore
    @JsonProperty
    private String password;

    /**
     * 账号状态（0正常 1停用）
     */
    private String status;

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
     * 创建时间
     */
    private Date createTime;

    /**
     * 部门名
     */
    @Translation(type = TransConstant.DEPT_ID_TO_NAME, mapper = "deptId")
    private String deptName;

    /**
     * 角色对象
     */
    private List<SysRoleVo> roles;

    /**
     * 角色组
     */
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
    @Translation(type = TransConstant.OSS_ID_TO_URL)
    private Long idCardFront;

    /**
     * 身份证反面（OSS对象ID）
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL)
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

    /**
     * 主岗位公司部门名称（翻译字段）
     */
    @Translation(type = TransConstant.DEPT_ID_TO_NAME, mapper = "mainPostDeptId")
    private String mainPostDeptName;

    /**
     * 兼任岗位公司部门名称（翻译字段）
     */
    private String otherPostDeptNames;

}
