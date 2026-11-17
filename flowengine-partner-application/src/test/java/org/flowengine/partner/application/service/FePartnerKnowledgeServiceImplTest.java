package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flowengine.partner.application.service.impl.FePartnerKnowledgeServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.flowengine.partner.domain.repository.FePartnerKnowledgeRepository;
import org.flowengine.partner.domain.repository.FePartnerServiceTicketRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * knowledge（只读投影）单测：usageCount 聚合 / hot≥3 / 逻辑删工单不计 / 空页短路 / 分页归一（契约 §5.4）。
 * 20261116-chenweihua：knowledge 无筛选参数、无归属收敛，page(int,int)；引用次数走工单端口 selectAlive 聚合。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerKnowledgeServiceImplTest {

    private final FakeKnowledgeRepo kbRepo = new FakeKnowledgeRepo();
    private final FakeTicketRepo ticketRepo = new FakeTicketRepo();
    private final FePartnerKnowledgeServiceImpl service =
        new FePartnerKnowledgeServiceImpl(kbRepo, ticketRepo);

    private FePartnerKnowledge kb(long id, String code) {
        FePartnerKnowledge kb = new FePartnerKnowledge();
        kb.setId(id).setCode(code).setCategory("fault").setTitle("条目" + code)
            .setSummary("标准解法摘要").setUpdatedAt("2026-10-03").setVersion(1).setDelFlag("0");
        return kb;
    }

    private FePartnerServiceTicket ticket(long id, String kbIdsJson, String delFlag) {
        FePartnerServiceTicket t = new FePartnerServiceTicket();
        t.setId(id).setTicketNo("TK-" + id).setKbIds(kbIdsJson).setDelFlag(delFlag);
        return t;
    }

    @Test
    void list_usageCount聚合与hot阈值() {
        kbRepo.seed(kb(5101L, "KB-2026-001"));
        kbRepo.seed(kb(5102L, "KB-2026-002"));
        // 5101 被 3 个在途工单引用（hot）；5102 被 1 个引用（不 hot）
        ticketRepo.seed(ticket(3101L, "[\"5101\"]", "0"));
        ticketRepo.seed(ticket(3102L, "[\"5101\",\"5102\"]", "0"));
        ticketRepo.seed(ticket(3103L, "[\"5101\"]", "0"));
        PageResult<FePartnerKnowledge> result = service.page(1, 10);
        Map<Long, FePartnerKnowledge> byId = result.getRows().stream()
            .collect(Collectors.toMap(FePartnerKnowledge::getId, k -> k));
        assertEquals(Integer.valueOf(3), byId.get(5101L).getUsageCount());
        assertTrue(byId.get(5101L).getHot());
        assertEquals(Integer.valueOf(1), byId.get(5102L).getUsageCount());
        assertFalse(byId.get(5102L).getHot());
    }

    @Test
    void list_逻辑删工单不计引用() {
        kbRepo.seed(kb(5101L, "KB-2026-001"));
        ticketRepo.seed(ticket(3101L, "[\"5101\"]", "0"));
        ticketRepo.seed(ticket(3102L, "[\"5101\"]", "1")); // 逻辑删，不计
        PageResult<FePartnerKnowledge> result = service.page(1, 10);
        assertEquals(Integer.valueOf(1), result.getRows().get(0).getUsageCount());
        assertFalse(result.getRows().get(0).getHot());
    }

    @Test
    void list_空页短路() {
        PageResult<FePartnerKnowledge> result = service.page(1, 10);
        assertEquals(0L, result.getTotal());
        assertTrue(result.getRows().isEmpty());
    }

    @Test
    void list_分页归一() {
        kbRepo.seed(kb(5101L, "KB-2026-001"));
        service.page(0, 0);
        assertEquals(1, kbRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, kbRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999);
        assertEquals(2, kbRepo.lastPageNum);
        assertEquals(500, kbRepo.lastPageSize, "pageSize 上限 500");
    }

    /** 知识 fake：内存 Map 承接，selectPage(int,int) 无筛选。 */
    private static final class FakeKnowledgeRepo implements FePartnerKnowledgeRepository {
        final Map<Long, FePartnerKnowledge> rows = new LinkedHashMap<>();
        int lastPageNum;
        int lastPageSize;

        void seed(FePartnerKnowledge kb) {
            rows.put(kb.getId(), kb);
        }

        private List<FePartnerKnowledge> alive() {
            return rows.values().stream().filter(k -> !"1".equals(k.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerKnowledge> selectPage(int pageNum, int pageSize) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerKnowledge> list = alive();
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerKnowledge selectById(Long id) {
            FePartnerKnowledge kb = rows.get(id);
            return kb == null || "1".equals(kb.getDelFlag()) ? null : kb;
        }

        @Override
        public Long insert(FePartnerKnowledge entity) {
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerKnowledge entity) {
            rows.put(entity.getId(), entity);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            return 0;
        }
    }

    /** 工单 fake：仅需 selectAlive（usageCount 聚合），其余端口方法占位。 */
    private static final class FakeTicketRepo implements FePartnerServiceTicketRepository {
        final Map<Long, FePartnerServiceTicket> rows = new LinkedHashMap<>();

        void seed(FePartnerServiceTicket t) {
            rows.put(t.getId(), t);
        }

        @Override
        public List<FePartnerServiceTicket> selectAlive() {
            return rows.values().stream().filter(t -> !"1".equals(t.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerServiceTicket> selectPage(int pageNum, int pageSize) {
            throw new UnsupportedOperationException("知识测试不使用工单分页");
        }

        @Override
        public FePartnerServiceTicket selectById(Long id) {
            return rows.get(id);
        }

        @Override
        public Long insert(FePartnerServiceTicket entity) {
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerServiceTicket entity) {
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            return 0;
        }
    }
}
