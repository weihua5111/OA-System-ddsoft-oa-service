package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-表单关注 PO
 * 
 * 20260605-陈伟华-修复：form_id 在数据库中是 varchar(64) 类型
 */
@Data
@TableName("form_follow_with_interest")
public class FormFollowPO {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 表单ID (数据库中是 varchar(64)) */
    @TableField("form_id")
    private String formId;

    /** 用户ID */
    @TableField("user_id")
    private String userId;

    /** 表单分类ID */
    @TableField("form_group")
    private String formGroup;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 删除标志 */
    @TableField("del_flag")
    private Integer delFlag;

    /** 创建者 */
    @TableField("create_by")
    private String createBy;
}
