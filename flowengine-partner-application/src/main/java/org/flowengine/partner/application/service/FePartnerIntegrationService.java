package org.flowengine.partner.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIntegration;
import org.flowengine.partner.domain.query.FePartnerIntegrationQuery;

/**
 * 外部集成应用服务（契约 05 卷 §5.9 专项族 integration / 附录 A.100.19，真源 demo/integration.ts）。
 *
 * <p>20261116-chenweihua：契约仅 list+sync 端点（C.18 retryLog/toggleIntegration 为 demo-only，不实现；
 * 无 SyncLog/FieldMapping 端点 ⇒ 不建 log/mapping 表）。status 输出经 judgeStatus 派生（种子 nominal 列仅留痕）。
 * sync 累加 SYNC_BATCH(32) 条 + lastSyncAt 当前时间，返回「{name} 同步完成：32 条成功」。</p>
 */
public interface FePartnerIntegrationService {

    /** 外部集成分页（kind/status/keyword 过滤；status 输出派生） */
    PageResult<FePartnerIntegration> pageIntegration(int pageNum, int pageSize, FePartnerIntegrationQuery query);

    /** 手动同步：不存在拦截、已暂停拦截，否则累加同步条数 + 最近同步时间，返回成功文案 */
    String sync(Long id);
}
