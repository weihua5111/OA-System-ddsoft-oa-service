package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260402-应用分类持久化对象
 * 对应表: fe_app_classify
 * 迁移自 jeespring-formdesign/FormApplicationGroup.java
 *
 * @author 陈伟华
 */
@Data
@TableName("fe_app_classify")
public class AppClassifyPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 分类ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 分类名称 */
    @TableField("group_name")
    private String groupName;

    /** 父级ID */
    @TableField("parent_id")
    private String parentId;

    /** 图标 */
    @TableField("icon")
    private String icon;

    /** App图标 */
    @TableField("app_icon")
    private String appIcon;

    /** 简介图 */
    @TableField("display_diagram")
    private String displayDiagram;

    /** 背景图片 */
    @TableField("background_image")
    private String backgroundImage;

    /** 排序 */
    @TableField("sort")
    private Integer sort;

    /** 置顶 */
    @TableField("topping")
    private Integer topping;

    /** 列表样式 */
    @TableField("list_style")
    private String listStyle;

    /** PC显示 */
    @TableField("pc_show")
    private String pcShow;

    /** App显示 */
    @TableField("app_show")
    private String appShow;

    /** 简介 */
    @TableField("brief_introduction")
    private String briefIntroduction;

    /** 标题颜色 */
    @TableField("title_colour")
    private String titleColour;

    /** 简介颜色 */
    @TableField("brief_introduction_colour")
    private String briefIntroductionColour;

    /** 待办工作 */
    @TableField("agency_work")
    private String agencyWork;

    /** 已办工作 */
    @TableField("work_done")
    private String workDone;

    /** 分组参数 */
    @TableField("group_parameter")
    private String groupParameter;

    /** 标题 */
    @TableField("title")
    private String title;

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

    /** 删除标志 */
    @TableField("del_flag")
    @TableLogic
    private Boolean delFlag;

    /** 备注 */
    @TableField("remark")
    private String remark;
}
