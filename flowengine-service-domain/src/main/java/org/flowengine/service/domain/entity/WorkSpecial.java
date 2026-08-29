package org.flowengine.service.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 办事专题实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("service_work_special")
public class WorkSpecial extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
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

    /** 状态 (0-正常 1-停用) */
    private String status;

    /** 排序 */
    private Integer sort;

    /** 删除标志 (0-存在 1-删除) */
    private String delFlag;
}
