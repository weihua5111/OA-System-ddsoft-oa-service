package org.flowengine.service.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.service.domain.entity.WorkSpecial;

/**
 * 办事专题业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = WorkSpecial.class, reverseConvertGenerate = false)
public class WorkSpecialBo extends BaseEntity {

    /** 专题ID */
    private Long id;

    /** 名称 */
    @NotBlank(message = "专题名称不能为空")
    @Size(max = 100, message = "专题名称长度不能超过100个字符")
    private String name;

    /** 栏目ID */
    private Long columnId;

    /** 栏目名称 */
    private String columnName;

    /** 类型 */
    private String type;

    /** 分类 */
    private String classification;

    /** 默认应用 */
    private String defaultApp;

    /** 显示按钮 */
    private String showButton;

    /** 图片 */
    private String image;

    /** 应用ID */
    private Long applicationId;

    /** Logo */
    private String logo;

    /** 标题 */
    private String title;

    /** 菜单ID */
    private Long menuId;

    /** 菜单名称 */
    private String menuName;

    /** 样式 */
    private String style;

    /** 背景类型 */
    private String backgroundType;

    /** 渐变配置 */
    private String gradient;

    /** 状态 (0-正常 1-停用) */
    private String status;

    /** 排序 */
    private Integer sort;
}
