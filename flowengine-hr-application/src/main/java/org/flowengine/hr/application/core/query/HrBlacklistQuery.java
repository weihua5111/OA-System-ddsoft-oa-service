package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 黑名单列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：name 模糊，phone 精确。
 */
@Data
@Accessors(chain = true)
public class HrBlacklistQuery {

    /** 姓名（模糊） */
    private String name;

    /** 联系电话（精确） */
    private String phone;
}