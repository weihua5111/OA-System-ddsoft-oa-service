package org.flowengine.admin.application.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.deser.std.NumberDeserializers;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * /app-admin 应用分类保存入参。
 *
 * <p>字段与新建分类弹窗一一对应，不再做旧表的 13 字段白名单映射；
 * 可留空的字符串由 Service 统一归一成空串，保证 DB 的 NOT NULL 约束不会被 null 击穿。
 */
@Data
@Schema(description = "应用管理分类保存参数")
public class AppAdminClassifySaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID，新增时不传")
    @JsonSerialize(using = ToStringSerializer.class)
    @JsonDeserialize(using = NumberDeserializers.LongDeserializer.class)
    private Long id;

    @Schema(description = "上级分类ID")
    private Long parentId;

    @Schema(description = "上级分类ID串")
    private String parentIds;

    @Schema(description = "分类名称")
    @NotBlank(message = "分类名称不能为空")
    private String groupName;

    @Schema(description = "分类标题")
    private String title;

    @Schema(description = "分类编码，为空时自动生成")
    private String classifyCode;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "是否显示：1-显示，0-隐藏")
    private String isShow;

    @Schema(description = "应用页面显示：1-显示，0-不显示")
    private String showInApps;

    @Schema(description = "PC显示")
    private String pcShow;

    @Schema(description = "APP显示")
    private String appShow;

    @Schema(description = "置顶")
    private String topping;

    @Schema(description = "列表样式")
    private String listStyle;

    @Schema(description = "待办范围")
    private String range;

    @Schema(description = "分类简介")
    private String briefIntroduction;

    @Schema(description = "标题颜色")
    private String titleColour;

    @Schema(description = "简介颜色")
    private String briefIntroductionColour;

    @Schema(description = "待办工作")
    private String agencyWork;

    @Schema(description = "已办工作")
    private String workDone;

    @Schema(description = "预留1")
    private String reserveOne;

    @Schema(description = "预留2")
    private String reserveTwo;

    @Schema(description = "预留3")
    private String reserveTre;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "PC图标")
    private String webIcon;

    @Schema(description = "背景图片")
    private String backgroundImage;

    @Schema(description = "背景色")
    private String backgroundColor;

    @Schema(description = "展示图")
    private String showImg;

    @Schema(description = "栏目")
    private String menuCss;

    @Schema(description = "导航样式")
    private String navigationCss;

    @Schema(description = "分组参数")
    private String groupParameter;

    @Schema(description = "分类类型")
    private String type;

    @Schema(description = "业务类型")
    private String businessType;

    /** 不设默认值：null 表示不改，避免局部保存把已有状态覆写成正常 */
    @Schema(description = "状态：0-正常，1-停用")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
