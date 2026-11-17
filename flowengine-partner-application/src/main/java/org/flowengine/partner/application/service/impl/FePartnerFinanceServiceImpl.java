package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.application.service.FePartnerFinanceService;
import org.flowengine.partner.application.support.PartnerFinanceCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerFinance;
import org.flowengine.partner.domain.repository.FePartnerFinanceRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 伙伴财务健康应用服务实现（契约 05 卷 §5.10 专项族 finance / 附录 A.100.23，真源 demo/finance.ts）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律）。投影只读，无增删改、无 version。
 * 仓储取全部未删除原始快照（partner_id 升序），服务层逐行 {@link PartnerFinanceCalc#fillHealth} 派生健康度，
 * 再按 demo financeHealthList 同套口径内存排序：levelWeight(risk0/warn1/healthy2) 升序、同级负债率降序，
 * 最后 subList 分页（零裸 SQL，排序不进 wrapper）。仓储返回不可变列表，排序前先拷贝为可变 ArrayList。</p>
 */
@Slf4j
@Service("partnerFinanceService")
@RequiredArgsConstructor
public class FePartnerFinanceServiceImpl implements FePartnerFinanceService {

    private final FePartnerFinanceRepository financeRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FePartnerFinance> pageFinance(int pageNum, int pageSize) {
        int num = pageNum <= 0 ? 1 : pageNum;
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        List<FePartnerFinance> all = new ArrayList<>(financeRepository.selectByPartnerIds(null));
        for (FePartnerFinance f : all) {
            PartnerFinanceCalc.fillHealth(f);
        }
        all.sort(Comparator.comparingInt((FePartnerFinance f) -> PartnerFinanceCalc.levelWeight(f.getLevel()))
                .thenComparing(FePartnerFinance::getDebtRatio, Comparator.reverseOrder()));
        int total = all.size();
        int from = Math.min((num - 1) * size, total);
        int to = Math.min(from + size, total);
        return PageResult.of(new ArrayList<>(all.subList(from, to)), total, num, size);
    }
}