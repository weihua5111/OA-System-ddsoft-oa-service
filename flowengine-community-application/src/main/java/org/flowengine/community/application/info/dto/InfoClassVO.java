package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息分类 VO
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息分类")
public class InfoClassVO {

    /** 分类ID */
    private Long id;

    /** 所属栏目ID */
    private Long columnId;

    /** 模块ID */
    private String moduleId;

    /** 分类名称 */
    private String name;

    /** 排序号 */
    private Integer sort;

    /** 分类简介 */
    private String description;

    /** Logo图标URL */
    private String logo;

    /** 展示标题 */
    private String title;

    /** 背景类型 */
    private Integer backgroundType;

    /** 背景色 */
    private String backgroundColor;

    /** 背景图URL */
    private String backgroundImage;

    /** 可见权限用户ID列表(JSON) */
    private String userList;
}