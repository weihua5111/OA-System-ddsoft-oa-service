package org.flowengine.workflow.domain.model.portal;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 首页轮播图领域模型（对应 fe_home_carousel 表）
 * <p>
 * 字段与 {@code HomeCarouselPO} 逐字同名：DTO 转换与前端 JSON 都按驼峰键取值，改名即破坏 API 契约。
 * <p>
 * 20261013-A0-2 lane A：application 层不再穿透 HomeCarouselPO，改由本模型承载。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class HomeCarousel {

    /** 主键ID */
    private Long id;

    /** 轮播图标题 */
    private String title;

    /** 轮播图片URL */
    private String imageUrl;

    /** 跳转链接 */
    private String linkUrl;

    /** 跳转方式：_self=当前窗口，_blank=新窗口 */
    private String target;

    /** 排序值（越小越靠前） */
    private Integer sortOrder;

    /** 显示状态：0=隐藏，1=显示 */
    private Integer status;

    /** 备注说明 */
    private String remark;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 是否删除：0=未删除，1=已删除 */
    private Integer delFlag;
}
