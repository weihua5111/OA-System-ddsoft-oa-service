package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户紧急联系人实体
 * 参照oa-jees… UserContactPerson实体
 */
@Data
@TableName("sys_user_contact")
public class SysUserContact implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long contactId;

    /** 用户ID */
    private Long userId;

    /** 联系人姓名 */
    @com.baomidou.mybatisplus.annotation.TableField("contact_name")
    private String name;

    /** 性别 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String sex;

    /** 年龄 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String age;

    /** 与用户关系 */
    private String relation;

    /** 手机号码 */
    private String phone;

    /** 通讯地址 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String address;

    /** 备注 */
    private String remark;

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
}
