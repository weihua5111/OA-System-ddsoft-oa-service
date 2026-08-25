package org.flowengine.market.admin.domain.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 专题 Bo
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketSpecialBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 专题名称 */
    private String name;

    /** 标题 */
    private String title;

    /** 副标题 */
    private String subTitle;

    /** 图标URL */
    private String iconUrl;

    /** 封面图 */
    private String coverImage;

    /** 路由URL */
    private String routeUrl;

    /** 描述 */
    private String description;

    /** 内容 */
    private String content;

    /** 排序 */
    private Integer sortOrder;

    /** 状态: 0-停用 1-启用 */
    private String status;

    /** 是否启用权限: 0-否 1-是 */
    private String enableAuth;

    /** 权限部门ID列表(逗号分隔) */
    private String authDeptIds;

    /** 权限用户ID列表(逗号分隔) */
    private String authUserIds;

    /** 创建时间开始 */
    private String createTimeFrom;

    /** 创建时间结束 */
    private String createTimeTo;
}
