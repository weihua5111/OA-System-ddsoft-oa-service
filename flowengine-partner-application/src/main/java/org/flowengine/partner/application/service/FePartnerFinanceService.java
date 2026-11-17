package org.flowengine.partner.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerFinance;

/**
 * 伙伴财务健康应用服务（契约 05 卷 §5.10 专项族 finance / 附录 A.100.23）。
 * 20261116-chenweihua：投影只读（仅 list，无增删改）。派生健康度由后端判定返回，
 * 列表按风险等级排序（risk→warn→healthy，同级负债率降序），内存排序+分页。
 */
public interface FePartnerFinanceService {

    /** 财务健康列表（派生 debtRatio/profitMargin/level/score/issues/advice 填充后排序分页） */
    PageResult<FePartnerFinance> pageFinance(int pageNum, int pageSize);
}