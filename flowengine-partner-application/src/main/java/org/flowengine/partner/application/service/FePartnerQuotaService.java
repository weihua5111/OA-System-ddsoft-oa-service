package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerQuotaAdjustCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaFreezeCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaOccupyCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaReleaseCmd;
import org.flowengine.partner.application.dto.PartnerQuotaIssueVO;
import org.flowengine.partner.application.dto.PartnerQuotaMetricsVO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerQuota;
import org.flowengine.partner.domain.entity.FePartnerQuotaUsage;
import org.flowengine.partner.domain.query.FePartnerQuotaQuery;

import java.util.List;

/**
 * 提货配额 X2 应用服务（契约 04 卷 §4.6，附录 A.100.22，company 档）。
 * 20261116-chenweihua：配额跨分公司统一治理，无归属列、豁免 owner 收敛。
 * 占用双闸（配额上限 + 伙伴授信联动，授信为 0 不拦）；按 quotaId+orderNo 幂等；
 * usedAmount 只由占用/释放流水回写；调整/冻结写 change_log 留痕。
 */
public interface FePartnerQuotaService {

    PageResult<FePartnerQuota> page(int pageNum, int pageSize, FePartnerQuotaQuery query);

    FePartnerQuota detail(Long id);

    /** 新建配额：返回自动/指定编号；成功文案「配额已创建：{quotaNo}」 */
    String create(PartnerQuotaCmd cmd);

    /** 修改配额（保守部分更新：不收 usedAmount/status；limitAmount 变更走 adjust 同守卫） */
    void update(PartnerQuotaCmd cmd);

    void remove(List<Long> ids);

    /** 该配额的占用/释放流水（createTime DESC, id DESC） */
    List<FePartnerQuotaUsage> usage(Long quotaId);

    /** 顶部 KPI（10 字段，demo quotaMetrics 同源） */
    PartnerQuotaMetricsVO metrics();

    /** 异常结论（只返回有非空 issues 的条目） */
    List<PartnerQuotaIssueVO> issues();

    /** 占用（双闸 + 幂等）：返回成功文案「已占用「{伙伴}」配额 {n} 万元（{编号}）」 */
    String occupy(PartnerQuotaOccupyCmd cmd);

    /** 释放（必填原因/单号）：返回成功文案「已释放「{伙伴}」配额 {n} 万元（{编号}）」 */
    String release(PartnerQuotaReleaseCmd cmd);

    /** 调整上限（≥0 且 ≥已占用，写 adjust 留痕）：返回「配额上限已调整为 {n} 万元」 */
    String adjust(PartnerQuotaAdjustCmd cmd);

    /** 冻结/解冻（冻结必填原因；过期/结束不能冻结，写留痕）：返回「配额已冻结」/「配额已解冻」 */
    String freeze(PartnerQuotaFreezeCmd cmd);
}