package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 应用市场设置 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketAppSettingsBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 名称 */
    @NotBlank(message = "名称不能为空")
    @Size(max = 100, message = "名称长度不能超过100个字符")
    private String name;

    /** Logo */
    private String logo;

    /** 描述 */
    private String description;

    /** 市场类型: 1-应用市场 2-表单市场 3-流程市场 */
    @NotBlank(message = "市场类型不能为空")
    private String marketType;

    /** 市场菜单(JSON) */
    private String marketMenu;

    /** 轮播图1 */
    private String carousel1;

    /** 轮播图2 */
    private String carousel2;

    /** 轮播图3 */
    private String carousel3;

    /** 轮播图4 */
    private String carousel4;

    /** 表单设置类型 */
    private String formSettingType;

    /** 选择的表单 */
    private String selectedForm;

    /** 表单轮播图1 */
    private String formCarousel1;

    /** 表单轮播图2 */
    private String formCarousel2;

    /** 流程设置类型 */
    private String processSettingType;

    /** 选择的流程 */
    private String selectedProcess;

    /** 流程轮播图1 */
    private String processCarousel1;

    /** 流程轮播图2 */
    private String processCarousel2;

    /** 是否免登录: 0-否 1-是 */
    private Integer isFreeLogin;

    /** 状态: 0-未发布 1-已发布 */
    private Integer status;

    /** 排序 */
    private Integer sort;
}
