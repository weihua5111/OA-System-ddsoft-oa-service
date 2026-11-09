package org.flowengine.admin.application.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * /app-admin 应用分类树节点。
 *
 * <p>同时输出 groupName（表单口径）与 classifyName（树展示口径），
 * 前端 buildTree、应用页分类筛选不必为新表单独改字段名。
 */
@Data
@Schema(description = "应用管理分类树节点")
public class AppAdminClassifyTreeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "上级分类ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    @Schema(description = "分类名称（表单口径）")
    private String groupName;

    @Schema(description = "分类名称（树展示口径）")
    private String classifyName;

    @Schema(description = "分类编码")
    private String classifyCode;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "是否显示")
    private String isShow;

    @Schema(description = "应用页面显示")
    private String showInApps;

    @Schema(description = "状态")
    private Integer status;

    /** 自引用节点不参与 equals/hashCode/toString，避免整棵树递归展开 */
    @Schema(description = "子节点")
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private List<AppAdminClassifyTreeVO> children;
}
