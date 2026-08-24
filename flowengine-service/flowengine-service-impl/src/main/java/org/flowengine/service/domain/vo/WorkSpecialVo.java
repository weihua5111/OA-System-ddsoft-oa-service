package org.flowengine.service.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.flowengine.service.domain.entity.WorkSpecial;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 办事专题视图对象
 */
@Data
@AutoMapper(target = WorkSpecial.class)
public class WorkSpecialVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 专题ID */
    private Long id;

    /** 名称 */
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

    /** 状态 */
    private String status;

    /** 排序 */
    private Integer sort;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;
}
