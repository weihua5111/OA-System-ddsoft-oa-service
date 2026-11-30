package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 对外公告过滤入参（契约 06 卷 §6.6 公开信息，附录 A PublicNoticeFilter）。
 * keyword 标题+正文+项目名模糊；category/type 单值；types 多类型并集；
 * resultOnly 只看结果公示（candidate/result）；limit 截断条数。
 *
 */
@Data
@Accessors(chain = true)
public class PublicNoticeFilter {

    private String keyword;
    private String category;
    private String type;
    private List<String> types;
    private Boolean resultOnly;
    private Integer limit;
}