package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.partner.application.service.FePartnerKnowledgeService;
import org.flowengine.partner.application.support.PartnerJsonText;
import org.flowengine.partner.application.support.ServiceCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.flowengine.partner.domain.repository.FePartnerKnowledgeRepository;
import org.flowengine.partner.domain.repository.FePartnerServiceTicketRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库条目应用服务（契约 05 卷 §5.4 专项族 service，只读投影）。
 * 20261116-chenweihua：只注入 Repository 端口（知识库端口 + 工单端口）。
 *
 * <p>usageCount/hot 派生口径逐字搬 demo kbUsage / PvTicketKb.vue：
 * 引用次数＝全部未删除工单 kbIds 含该条目 id 的工单数（实时聚合，不是人工计数）；
 * hot＝usageCount ≥ KB_HOT_USAGE（3），高频条目应优先复核维护。
 * 聚合走工单端口 selectAlive（不分页，仅供聚合，不用于 list 端点）。
 *
 * <p>契约无 knowledge create 端点：与 03 卷 terminalStore 只读桥接同口径，
 * 不补业务种子、不扩契约加 CRUD（§5.13）；link-knowledge 的引用校验在工单服务。
 */
@Service("partnerKnowledgeService")
@RequiredArgsConstructor
public class FePartnerKnowledgeServiceImpl implements FePartnerKnowledgeService {

    private final FePartnerKnowledgeRepository knowledgeRepository;
    private final FePartnerServiceTicketRepository ticketRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FePartnerKnowledge> page(int pageNum, int pageSize) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        PageResult<FePartnerKnowledge> result = knowledgeRepository.selectPage(num, size);
        if (result.getRows().isEmpty()) {
            return result;
        }
        Map<String, Integer> usage = countUsage();
        for (FePartnerKnowledge kb : result.getRows()) {
            int count = usage.getOrDefault(String.valueOf(kb.getId()), 0);
            kb.setUsageCount(count);
            kb.setHot(count >= ServiceCalc.KB_HOT_USAGE);
        }
        return result;
    }

    /** 遍历全部未删除工单的 kbIds，按条目 id 计数（demo kbUsage 同口径） */
    private Map<String, Integer> countUsage() {
        Map<String, Integer> usage = new HashMap<>();
        List<FePartnerServiceTicket> tickets = ticketRepository.selectAlive();
        for (FePartnerServiceTicket t : tickets) {
            for (String kbId : PartnerJsonText.readStringList(t.getKbIds())) {
                usage.merge(kbId, 1, Integer::sum);
            }
        }
        return usage;
    }
}