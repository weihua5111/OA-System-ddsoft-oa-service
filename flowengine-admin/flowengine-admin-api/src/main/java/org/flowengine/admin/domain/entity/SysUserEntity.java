package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import lombok.Data;
import org.flowengine.admin.web.support.EmailMaskSerializer;
import org.flowengine.admin.web.support.IdCardMaskSerializer;
import org.flowengine.admin.web.support.PhoneMaskSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统用户Domain实体
 * 参照oa-jees… jeespring User实体，保留核心字段
 */
@Data
@TableName("sys_user")
public class SysUserEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("user_id")
    private Long userId;

    /** 归属部门ID */
    private Long deptId;

    /** 归属公司ID */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Long companyId;

    /** 登录账号 */
    private String userName;

    /** 用户昵称/姓名 */
    private String nickName;

    /** 用户类型 */
    private String userType;

    /** 邮箱（响应脱敏） */
    @JsonSerialize(using = EmailMaskSerializer.class)
    private String email;

    /** 手机号码（响应脱敏） */
    @JsonSerialize(using = PhoneMaskSerializer.class)
    private String phonenumber;

    /** 用户性别（0=男，1=女，2=未知） */
    private String sex;

    /** 头像地址 */
    private String avatar;

    /** 密码（永不序列化输出） */
    @JsonIgnore
    private String password;

    /** 盐加密（永不序列化输出） */
    @JsonIgnore
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String salt;

    /** 状态（0=正常，1=停用） */
    private String status;

    /** 删除标志（0=存在，1=删除） */
    private String delFlag;

    /** 最后登录IP */
    private String loginIp;

    /** 最后登录时间 */
    private LocalDateTime loginDate;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    // ==================== 扩展字段（来自oa-jees… User实体） ====================

    /** 工号 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String no;

    /** 电话（响应脱敏） */
    @JsonSerialize(using = PhoneMaskSerializer.class)
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String phone;

    /** 用户状态（Y=正常，N=异常） */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String loginFlag;

    /** 上级用户ID */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Long leaderId;

    /** 身份证号（响应脱敏） */
    @JsonSerialize(using = IdCardMaskSerializer.class)
    private String idCard;

    /** 入职日期 */
    private String entryDate;

    /** 生日 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String birthday;

    /** 籍贯 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String nativePlace;

    /** 现住址 */
    private String address;

    /** 微信ID */
    @com.baomidou.mybatisplus.annotation.TableField("wechat")
    private String wechatId;

    /** QQ ID */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String qqId;

    /** 紧急联系人 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String emergencyContact;

    /** 紧急联系电话（响应脱敏） */
    @JsonSerialize(using = PhoneMaskSerializer.class)
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String emergencyPhone;

    /** 职位ID */
    private Long postId;

    /** 签名图片 */
    @com.baomidou.mybatisplus.annotation.TableField("user_signature")
    private String signatureUrl;

    /** 排序号 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer sortNum;

    /** 是否演示用户 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String demoFlag;
}
