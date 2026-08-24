package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260402-快捷应用持久化对象
 * 对应表: fe_app_quickly
 *
 * @author 陈伟华
 */
@Data
@TableName("fe_app_quickly")
public class AppQuicklyPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 标题 */
    @TableField("title")
    private String title;

    /** 应用列表(JSON字符串) */
    @TableField("app_list")
    private String appList;

    /** 图片 */
    @TableField("img")
    private String img;

    /** 排序号 */
    @TableField("sort_no")
    private Integer sortNo;

    /** 状态 */
    @TableField("status")
    private String status;

    /** 删除标志 */
    @TableField("del_flag")
    @TableLogic
    private Boolean delFlag;

    /** 创建者 */
    @TableField("create_by")
    private String createBy;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField("update_by")
    private String updateBy;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 备注 */
    @TableField("remark")
    private String remark;
}
