package org.flowengine.monitor.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 用户扩展持久化对象
 * @author ChenWeihua
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user_extend")
public class SysUserExtendPO extends SysBaseEntityPO {

    /** 扩展ID */
    @TableId(value = "extend_id", type = IdType.AUTO)
    private Long extendId;

    /** 用户ID */
    @TableField("user_id")
    private Long userId;

    /** 工号 */
    @TableField("no")
    private String no;

    /** 电话 */
    @TableField("phone")
    private String phone;

    /** 部门编号 */
    @TableField("office_num")
    private String officeNum;

    /** 副部门ID */
    @TableField("vice_office")
    private String viceOffice;

    /** 副部门名称 */
    @TableField("vice_office_name")
    private String viceOfficeName;

    /** 兼职部门ID列表 */
    @TableField("office_ids")
    private String officeIds;

    /** 入职时间 */
    @TableField("entry_date")
    private LocalDateTime entryDate;

    /** 工作年限 */
    @TableField("entry_year")
    private String entryYear;

    /** 生日 */
    @TableField("birthday")
    private LocalDateTime birthday;

    /** 籍贯 */
    @TableField("native_place")
    private String nativePlace;

    /** 岗位 */
    @TableField("post")
    private String post;

    /** 岗位名称 */
    @TableField("post_name")
    private String postName;

    /** 职位等级 */
    @TableField("position_level")
    private String positionLevel;

    /** 岗位级别 */
    @TableField("post_level")
    private String postLevel;

    /** 在职状态 */
    @TableField("on_the_job")
    private String onTheJob;

    /** 角色 */
    @TableField("user_role")
    private String userRole;

    /** 证件号码 */
    @TableField("auth_number")
    private String authNumber;

    /** 证件名称 */
    @TableField("auth_name")
    private String authName;

    /** 登录保护 */
    @TableField("login_protect")
    private String loginProtect;

    /** 地址 */
    @TableField("address")
    private String address;

    /** 现住地址 */
    @TableField("current_address")
    private String currentAddress;

    /** 家庭地址 */
    @TableField("home_address")
    private String homeAddress;

    /** 身份证号 */
    @TableField("card_id")
    private String cardId;

    /** 学历 */
    @TableField("degree")
    private String degree;

    /** 专业 */
    @TableField("profession")
    private String profession;

    /** 婚姻状况 */
    @TableField("marital_status")
    private String maritalStatus;

    /** 政治面貌 */
    @TableField("political")
    private String political;

    /** 常用语言 */
    @TableField("common_language")
    private String commonLanguage;

    /** 是否党员 */
    @TableField("is_party_member")
    private Boolean isPartyMember;

    /** 入党时间 */
    @TableField("join_date")
    private LocalDateTime joinDate;

    /** 入党地点 */
    @TableField("join_address")
    private String joinAddress;

    /** 加入类型 */
    @TableField("join_type")
    private String joinType;

    /** 转正时间 */
    @TableField("worker_date")
    private LocalDateTime workerDate;

    /** 转正情况 */
    @TableField("worker_info")
    private String workerInfo;

    /** 变化记录 */
    @TableField("update_log")
    private String updateLog;

    /** 身份证正面 */
    @TableField("frontcard_image")
    private String frontcardImage;

    /** 身份证反面 */
    @TableField("backcard_image")
    private String backcardImage;

    /** 电子照片 */
    @TableField("electronic_photo")
    private String electronicPhoto;

    /** 二维码 */
    @TableField("qr_code")
    private String qrCode;

    /** 微信二维码 */
    @TableField("wxqrcode")
    private String wxqrcode;

    /** 小程序ID */
    @TableField("oauth_id")
    private String oauthId;

    /** 小程序密钥 */
    @TableField("oauth_secret")
    private String oauthSecret;

    /** 签名图片 */
    @TableField("autograph_photo")
    private String autographPhoto;

    /** 排序号 */
    @TableField("sort_num")
    private Integer sortNum;

    /** 演示用户 */
    @TableField("demo_flag")
    private Boolean demoFlag;

    /** 界面应用标识 */
    @TableField("login_user")
    private String loginUser;

    /** 界面登录时间 */
    @TableField("login_user_time")
    private LocalDateTime loginUserTime;

    /** 用户等级 */
    @TableField("grade")
    private Integer grade;

    /** 文档数量 */
    @TableField("file_num")
    private Integer fileNum;

    /** IM部门名称 */
    @TableField("im_dept_name")
    private String imDeptName;
}
