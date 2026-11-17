package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 外部集成列表查询条件（契约 05 卷 §5.9 integration 读面 / 附录 A.100.19）。
 * 20261116-chenweihua：kind/status/keyword 过滤；默认排序 createTime DESC → id ASC（种子 createTime 相等即 id 升序＝种子序）。
 */
@Data
@Accessors(chain = true)
public class FePartnerIntegrationQuery {

    /** 类型精确：erp/srm/tax/bank/crm/wms */
    private String kind;

    /** nominal 状态精确：connected/degraded/disconnected/paused（输出仍经 judgeStatus 派生） */
    private String status;

    /** 关键字：接口名称 / 端点 / 负责人模糊（OR） */
    private String keyword;

    /** 排序字段（白名单：kind/name/status/syncCount/failCount/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}