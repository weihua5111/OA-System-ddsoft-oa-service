package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260402-最近使用应用持久化对象
 * 对应表: fe_app_recently_used
 *
 * @author 陈伟华
 */
@Data
@TableName("fe_app_recently_used")
public class AppRecentlyUsedPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 应用ID */
    @TableField("app_id")
    private String appId;

    /** 来源 */
    @TableField("source")
    private String source;

    /** 用户ID */
    @TableField("user_id")
    private String userId;

    /** 点击次数 */
    @TableField("click_nums")
    private Integer clickNums;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 角标数（非数据库字段） */
    @TableField(exist = false)
    private Integer num;

    /** 应用名称（非数据库字段） */
    @TableField(exist = false)
    private String appName;

    /** 应用图标（非数据库字段） */
    @TableField(exist = false)
    private String appIcon;

    /** 链接类型（非数据库字段） */
    @TableField(exist = false)
    private String linkType;

    /** 链接URL（非数据库字段） */
    @TableField(exist = false)
    private String linkUrl;
}
