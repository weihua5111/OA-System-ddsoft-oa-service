package org.flowengine.crm.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Map;

/**
 * 导出任务的一列。
 *
 * <p>20261026-chenweihua：key 是实体的属性名（前端当前列设置的结果），
 * 取值时按 key 从实体里取；取不到的列（例如「未跟进天数」这种前端算出来的列）
 * 留空字符串即可，**不能报错** —— 报错了整份导出就废了，
 * 而用户要的只是那一列没有值。
 *
 * <p>20261103-chenweihua（BP-10）：<b>labels 是这一列自己的码 → 文案表</b>。
 * 导出文件必须与屏幕所见一致，而有些码在全局状态码表里是**另一个含义**：
 * 变更类型的 'transfer' 是「转移」，付款方式的 'transfer' 是「转账」——
 * 全局表只能二选一，选错了会让付款方式的导出文件写成「转账」还是「转移」都有人错。
 * 前端本来就有每列的中文映射（屏幕上是前端渲染的），
 * 让它随列一起传下来，后端就不必在两侧各维护一份标签表。
 */
@Data
@Accessors(chain = true)
public class CrmExportColumn {

    /** 字段 key（与实体属性名一致） */
    private String key;

    /** 表头文案 */
    private String title;

    /** 这一列的码 → 文案表；为空时走后端全局状态码表 */
    private Map<String, String> labels;
}
