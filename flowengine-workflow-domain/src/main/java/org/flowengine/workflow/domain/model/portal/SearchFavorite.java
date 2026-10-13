package org.flowengine.workflow.domain.model.portal;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 搜索收藏领域模型（对应 fe_search_favorite 表）
 * <p>
 * 20261013-A0-2 lane：字段与 SearchFavoritePO 逐字同名同序，
 * 仅是为了让 application 层不再穿透 infrastructure 的 PO，本身不承载额外行为。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class SearchFavorite {

    /** 主键ID */
    private Long id;

    /** 用户ID */
    private String userId;

    /** 收藏关键词 */
    private String keyword;

    /** 收藏名称（用户自定义名称） */
    private String name;

    /** 搜索类型：workflow=工作流，document=文档，all=全部 */
    private String searchType;

    /** 附加筛选条件（JSON格式） */
    private String filterParams;

    /** 备注说明 */
    private String remark;

    /** 排序值 */
    private Integer sortOrder;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
