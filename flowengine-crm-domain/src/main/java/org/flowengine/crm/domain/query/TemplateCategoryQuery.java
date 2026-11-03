package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 模板分类查询条件（BP-07）。
 *
 * <p>20261102-chenweihua：原型《分类管理》面板只有「分类名称」一个筛选位，
 * 但短信与邮件各有一份分类管理面板 ⇒ 查询必须带 {@code categoryType}，
 * 否则一个面板会把另一个渠道的分类也列出来。
 */
@Data
@Accessors(chain = true)
public class TemplateCategoryQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键词：分类名称 */
    private String keyword;

    /** 分类类型：sms / email；为空则不过滤 */
    private String categoryType;

    /** 是否启用：1 / 0；为空则不过滤 */
    private String enabled;
}
