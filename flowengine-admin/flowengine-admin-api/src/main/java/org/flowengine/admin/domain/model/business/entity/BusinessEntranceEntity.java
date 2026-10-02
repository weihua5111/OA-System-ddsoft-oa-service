package org.flowengine.admin.domain.model.business.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 业务新建入口配置实体（sys_business_entrance）
 * 承载 add-business-setting.vue 的业务入口配置
 *
 * @author ChenWeihua
 */
@Data
public class BusinessEntranceEntity {

    /** 主键 */
    private Long id;

    /** 标题 */
    private String title;

    /** 标题颜色 */
    private String color;

    /** 标题字号 */
    private String fontSize;

    /** 简介 */
    private String blurb;

    /** 简介颜色 */
    private String blurbColor;

    /** 流程名称 */
    private String flowName;

    /** 流程列表(JSON) */
    private String flowList;

    /** 栏目列表(JSON) */
    private String columnList;

    /** 图片列表(逗号分隔) */
    private String imgList;

    /** 样式 */
    private String style;

    /** 轮播方案 */
    private String rotationProgram;

    /** 信息栏目(JSON) */
    private String informationColumn;

    /** 应用分类(JSON) */
    private String applicationClassification;

    /** 排序 */
    private Integer sort;

    /** 状态:1-启用,0-停用 */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志:0-未删除,1-已删除 */
    private String delFlag;
}