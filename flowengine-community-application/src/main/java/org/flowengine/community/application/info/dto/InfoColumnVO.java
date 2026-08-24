package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 信息栏目 VO（含栏目下的分类列表，首页/栏目树接口返回）
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息栏目")
public class InfoColumnVO {

    /** 栏目ID */
    private Long id;

    /** 模块ID */
    private String moduleId;

    /** 栏目名称 */
    private String name;

    /** 排序号 */
    private Integer sort;

    /** 栏目简介 */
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

    /** 栏目下的分类列表 */
    private List<InfoClassVO> classList;
}