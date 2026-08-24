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

    @TableId("contact_id")
    private Long contactId;

    /** 用户ID */
    private Long userId;

    /** 联系人姓名 */
    private String name;

    /** 性别 */
    private String sex;

    /** 年龄 */
    private String age;

    /** 与用户关系 */
    private String relation;

    /** 手机号码 */
    private String phone;

    /** 通讯地址 */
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
