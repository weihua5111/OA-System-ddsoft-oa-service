package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户扩展信息完整实体
 * 包含用户的所有扩展信息：工作经历、学历、联系人
 */
@Data
@TableName("sys_user_extension")
public class SysUserExtension implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long extensionId;

    /** 用户ID */
    private Long userId;

    // ==================== 用户基本信息扩展 ====================

    /** 身份证号 */
    private String idCard;

    /** 证件类型（20261114：个人中心「个人信息」新增） */
    private String idType;

    /** 证件有效期（文本，兼容「长期」等描述） */
    private String idExpiry;

    /** 籍贯 */
    private String nativePlace;

    /** 现住址 */
    @com.baomidou.mybatisplus.annotation.TableField("live_address")
    private String address;

    /**
     * 身份证地址
     * 实表列名 id_card_address；字段名 homeAddress 是历史命名，保持不动以免影响
     * flowengine-application / monitor 的同名字段引用。
     */
    @com.baomidou.mybatisplus.annotation.TableField("id_card_address")
    private String homeAddress;

    /**
     * 生日（实表 DATE 列，用 LocalDate 避免多出无意义的时分秒）
     * <p>清空由 clearBirthday 标记 + 定向 UPDATE 完成，见 SysUserExtensionService#saveMyExtension；
     * 不能给本字段加 updateStrategy=ALWAYS，否则只保存通讯信息时会把生日误清空。
     */
    @TableField("birth_date")
    private LocalDate birthday;

    /** 民族 */
    private String nation;

    /** 国籍 */
    private String nationality;

    /** 英文名 */
    private String englishName;

    /** 政治面貌 */
    private String political;

    /** 婚姻状况 */
    private String maritalStatus;

    /** 户口性质 */
    private String hukouType;

    /** 户口所在地 */
    private String hukouAddress;

    /** 首次参加工作日期（清空同样走 clearFirstWorkDate 标记） */
    @TableField("first_work_date")
    private LocalDate firstWorkDate;

    /**
     * 清空生日标记：仅个人中心使用，不落库
     * <p>全局 updateStrategy=NOT_NULL，updateById 写不进 null，因此用标记位触发定向 UPDATE。
     */
    @TableField(exist = false)
    private Boolean clearBirthday;

    /** 清空首次参加工作日期标记：仅个人中心使用，不落库 */
    @TableField(exist = false)
    private Boolean clearFirstWorkDate;

    /** 个人社保账号 */
    private String socialSecurityNo;

    /** 个人公积金账号 */
    private String housingFundNo;

    /** QQ（个人中心「通讯信息」，20261114 新增） */
    private String qq;

    /** 家庭住址（个人中心「通讯信息」，20261114 新增；现住址用 address/live_address） */
    private String familyAddress;

    /** 血型 */
    private String bloodType;

    /** 宗教信仰 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String religion;

    /** 身高(cm) */
    private Integer height;

    /** 体重(kg) */
    private Integer weight;

    /** QQ号 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String qqId;

    /** 微信ID */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String wechatId;

    /** 紧急联系人 */
    private String emergencyContact;

    /** 紧急联系电话 */
    private String emergencyPhone;

    /** 入职日期 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private LocalDateTime entryDate;

    /** 转正日期 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private LocalDateTime regularDate;

    /** 工作年限 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer workYears;

    /** 员工状态（0=在职，1=离职，2=实习） */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String employeeStatus;

    /** 离职日期 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private LocalDateTime leaveDate;

    /** 离职原因 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String leaveReason;

    // ==================== 合同信息 ====================

    /** 合同类型 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String contractType;

    /** 合同开始日期 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private LocalDateTime contractStartDate;

    /** 合同结束日期 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private LocalDateTime contractEndDate;

    /** 合同期限 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String contractPeriod;

    // ==================== 头像和签名 ====================

    /** 签名图片URL */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String signatureUrl;

    /** 电子照片URL */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String photoUrl;

    /** 身份证正面 */
    // 20261022-chenweihua：实表无此列——身份证正反面在 sys_user.id_card_front / id_card_back，
    // 扩展表只存身份证号与户籍地址，不重复存图片地址。
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String idCardFrontUrl;

    /** 身份证反面 */
    // 20261022-chenweihua：同上，实表无此列。
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String idCardBackUrl;

    // ==================== 系统字段 ====================

    /** 删除标志（0=存在，1=删除） */
    private String delFlag;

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

    // ==================== 常量定义 ====================

    public static final String EMPLOYEE_STATUS_ON_JOB = "0";      // 在职
    public static final String EMPLOYEE_STATUS_LEAVE = "1";       // 离职
    public static final String EMPLOYEE_STATUS_PROBATION = "2";   // 实习
}
