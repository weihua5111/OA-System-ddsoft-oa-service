package org.flowengine.monitor.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 部门扩展持久化对象
 * @author ChenWeihua
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_dept_extend")
public class SysDeptExtendPO extends SysBaseEntityPO {

    /** 扩展ID */
    @TableId(value = "extend_id", type = IdType.AUTO)
    private Long extendId;

    /** 部门ID */
    @TableField("dept_id")
    private Long deptId;

    /** 部门编码 */
    @TableField("code")
    private String code;

    /** 上级部门编码 */
    @TableField("parent_code")
    private String parentCode;

    /** 组织代码 */
    @TableField("organization_code")
    private String organizationCode;

    /** 机构类型(1公司2部门3小组) */
    @TableField("type")
    private String type;

    /** 机构等级 */
    @TableField("grade")
    private String grade;

    /** 是否党组织 */
    @TableField("is_dang")
    private Boolean isDang;

    /** 联系地址 */
    @TableField("address")
    private String address;

    /** 邮政编码 */
    @TableField("zip_code")
    private String zipCode;

    /** 负责人 */
    @TableField("master")
    private String master;

    /** 传真 */
    @TableField("fax")
    private String fax;

    /** 部门收发员 */
    @TableField("receiver")
    private String receiver;

    /** 加入审核类型 */
    @TableField("join_review_type")
    private String joinReviewType;

    /** 免审核天数 */
    @TableField("join_review_days")
    private Integer joinReviewDays;

    /** 免审核到期时间 */
    @TableField("join_review_expiry_date")
    private LocalDateTime joinReviewExpiryDate;

    /** 抄送标题 */
    @TableField("copy_title")
    private String copyTitle;

    /** 是否有子部门 */
    @TableField("has_children")
    private Boolean hasChildren;

    /** 快速添加子部门列表 */
    @TableField("child_dept_list")
    private String childDeptList;

    /** 微信数字码唯一编号 */
    @TableField("wechat_num_code")
    private Integer wechatNumCode;
}
