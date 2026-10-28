package org.flowengine.crm.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 导出任务的一列。
 *
 * <p>20261026-chenweihua：key 是实体的属性名（前端当前列设置的结果），
 * 取值时按 key 从实体里取；取不到的列（例如「未跟进天数」这种前端算出来的列）
 * 留空字符串即可，**不能报错** —— 报错了整份导出就废了，
 * 而用户要的只是那一列没有值。
 */
@Data
@Accessors(chain = true)
public class CrmExportColumn {

    /** 字段 key（与实体属性名一致） */
    private String key;

    /** 表头文案 */
    private String title;
}
