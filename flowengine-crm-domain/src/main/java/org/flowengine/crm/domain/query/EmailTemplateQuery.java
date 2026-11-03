package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 邮件模板查询条件（BP-07）。
 *
 * <p>20261102-chenweihua：与短信模板同构，只是关键词打在「模板标题」上。
 */
@Data
@Accessors(chain = true)
public class EmailTemplateQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键词：模板标题 */
    private String keyword;

    /** 分类 id */
    private Long categoryId;

    /** 创建人 id */
    private Long createById;

    /** 创建时间区间起 */
    private LocalDateTime dateStart;

    /** 创建时间区间止 */
    private LocalDateTime dateEnd;
}
