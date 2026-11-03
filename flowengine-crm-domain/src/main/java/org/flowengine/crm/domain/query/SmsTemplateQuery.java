package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 短信模板查询条件（BP-07）。
 *
 * <p>20261102-chenweihua：原型《短信模板》的筛选行是
 * 「搜索关键词 / 模板分类 / 创建时间 / 创建人员」，
 * 四项都要能真的筛 —— 前端此前把「创建时间」控件画出来了但没接进请求，
 * 那是「界面上有、点了没反应」，必须补上。
 */
@Data
@Accessors(chain = true)
public class SmsTemplateQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键词：模板内容 */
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
