package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 最近使用应用值对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_app_recently_used")
public class AppRecentlyUsed implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 应用ID */
    private String appId;

    /** 来源 */
    private String source;

    /** 用户ID */
    private String userId;

    /** 点击次数 */
    private Integer clickNums;

    private LocalDateTime createTime;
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
