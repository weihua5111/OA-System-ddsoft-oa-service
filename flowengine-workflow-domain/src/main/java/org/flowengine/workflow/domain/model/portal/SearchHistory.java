package org.flowengine.workflow.domain.model.portal;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 搜索历史领域模型（对应 fe_search_history 表）
 * <p>
 * 20261013-A0-2 lane：字段与 SearchHistoryPO 逐字同名同序，
 * 仅是为了让 application 层不再穿透 infrastructure 的 PO，本身不承载额外行为。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class SearchHistory {

    /** 主键ID */
    private Long id;

    /** 用户ID */
    private String userId;

    /** 搜索关键词 */
    private String keyword;

    /** 搜索类型：workflow=工作流，document=文档，all=全部 */
    private String searchType;

    /** 搜索来源模块 */
    private String sourceModule;

    /** 搜索结果数量 */
    private Integer resultCount;

    /** 点击次数 */
    private Integer clickCount;

    /** 创建时间 */
    private LocalDateTime createTime;
}
