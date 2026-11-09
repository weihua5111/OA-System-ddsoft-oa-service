package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * /app-admin 独立应用分类实体，对应 sys_app_admin_classify。
 *
 * <p>字段直接沿用「新建应用分类」弹窗的表单字段名，避免再出现表单里能填、
 * 保存时被白名单丢掉的情况。与 sys_app_classify 不是同一张表，也不做双向同步。
 */
@Data
@TableName("sys_app_admin_classify")
public class AppAdminClassifyEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @TableField("parent_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    @TableField("parent_ids")
    private String parentIds;

    @TableField("group_name")
    private String groupName;

    @TableField("title")
    private String title;

    @TableField("classify_code")
    private String classifyCode;

    @TableField("sort")
    private Integer sort;

    @TableField("is_show")
    private String isShow;

    @TableField("show_in_apps")
    private String showInApps;

    @TableField("pc_show")
    private String pcShow;

    @TableField("app_show")
    private String appShow;

    @TableField("topping")
    private String topping;

    @TableField("list_style")
    private String listStyle;

    /** 表单字段叫 range，列名避开 PG 的 range 类型名 */
    @TableField("todo_range")
    private String range;

    @TableField("brief_introduction")
    private String briefIntroduction;

    @TableField("title_colour")
    private String titleColour;

    @TableField("brief_introduction_colour")
    private String briefIntroductionColour;

    @TableField("agency_work")
    private String agencyWork;

    @TableField("work_done")
    private String workDone;

    @TableField("reserve_one")
    private String reserveOne;

    @TableField("reserve_two")
    private String reserveTwo;

    @TableField("reserve_tre")
    private String reserveTre;

    @TableField("icon")
    private String icon;

    @TableField("web_icon")
    private String webIcon;

    @TableField("background_image")
    private String backgroundImage;

    @TableField("background_color")
    private String backgroundColor;

    @TableField("show_img")
    private String showImg;

    @TableField("menu_css")
    private String menuCss;

    @TableField("navigation_css")
    private String navigationCss;

    @TableField("group_parameter")
    private String groupParameter;

    @TableField("type")
    private String type;

    @TableField("business_type")
    private String businessType;

    @TableField("status")
    private Integer status;

    @TableField("remark")
    private String remark;

    @TableField("tenant_id")
    private Long tenantId;

    /** 自动填充器对非 BaseEntity 只填时间，createBy/updateBy 由 Service 显式写入 */
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    private String createBy;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_by", fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    @TableField("del_flag")
    private String delFlag;

    /**
     * 兼容别名：前端分类树、/wecom/apps-standalone 等仍读 classifyName/code/name，
     * 保留这些输出就不必改动既有展示代码；写入侧只认表单原字段名。
     */
    @JsonProperty("classifyName")
    public String getClassifyName() {
        return groupName;
    }

    @JsonProperty("name")
    public String getName() {
        return groupName;
    }

    @JsonProperty("code")
    public String getCode() {
        return classifyCode;
    }
}
