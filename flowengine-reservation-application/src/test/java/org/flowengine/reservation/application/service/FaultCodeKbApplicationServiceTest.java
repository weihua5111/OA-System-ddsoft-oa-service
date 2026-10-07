package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.entity.FeRsvFaultCode;
import org.flowengine.reservation.domain.entity.FeRsvKb;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.domain.repository.FeRsvFaultCodeRepository;
import org.flowengine.reservation.domain.repository.FeRsvKbRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlaPolicyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 故障分类树与知识库测试。
 * 20261007-chenweihua：选故障码同时定下走哪档 SLA，
 * 且删除父节点会让子树变孤儿，所以环检测与删除校验必须钉住。
 */
@Tag("dev")
@DisplayName("故障分类树与知识库")
class FaultCodeKbApplicationServiceTest {

    private FaultCodeKbApplicationService service;
    private List<FeRsvFaultCode> codes;
    private List<FeRsvKb> kbList;
    private List<FeRsvSlaPolicy> policies;

    @BeforeEach
    void setUp() {
        codes = new ArrayList<>();
        kbList = new ArrayList<>();
        policies = new ArrayList<>();
        service = new FaultCodeKbApplicationService(
                new StubFaultCodeRepository(), new StubKbRepository(), new StubSlaRepository());
    }

    // ===== 祖先链 =====

    @Test
    @DisplayName("祖先链由近及远：自身 → 父 → 祖")
    void ancestorChainOrder() {
        buildThreeLevelTree();
        List<FeRsvFaultCode> chain = service.listAncestors(3L);
        assertEquals(3, chain.size());
        assertEquals(3L, chain.get(0).getId());
        assertEquals(2L, chain.get(1).getId());
        assertEquals(1L, chain.get(2).getId());
    }

    @Test
    @DisplayName("根节点祖先链只含自身")
    void rootAncestorChain() {
        buildThreeLevelTree();
        assertEquals(1, service.listAncestors(1L).size());
    }

    @Test
    @DisplayName("不存在的节点返回空链")
    void unknownNodeEmptyChain() {
        buildThreeLevelTree();
        assertTrue(service.listAncestors(999L).isEmpty());
        assertTrue(service.listAncestors(null).isEmpty());
    }

    @Test
    @DisplayName("数据成环时不无限循环")
    void cyclicDataDoesNotHang() {
        FeRsvFaultCode a = code(1L, null, "A");
        FeRsvFaultCode b = code(2L, 1L, "B");
        // 手动造环：a 的父是 b，b 的父是 a
        a.setParentId(2L);
        codes.add(a);
        codes.add(b);
        // visited 兼作环检测，否则会一直走到栈溢出，整条请求失败
        assertEquals(2, service.listAncestors(1L).size());
    }

    // ===== SLA 兜底 =====

    @Test
    @DisplayName("自己配了 SLA 就用自己的")
    void resolveSlaPrefersSelf() {
        buildThreeLevelTree();
        policies.add(sla(100L));
        codes.get(1).setDefaultSlaId(100L); // 节点 id=2 配了 SLA
        codes.get(2).setDefaultSlaId(200L); // 节点 id=3 配了另一个
        policies.add(sla(200L));
        // 查 id=3（子），应优先用自己的 200 而不是父的 100
        assertEquals(200L, service.resolveSla(3L).getId());
    }

    @Test
    @DisplayName("自己没配则沿祖先向上找")
    void resolveSlaFallsBackToAncestor() {
        buildThreeLevelTree();
        policies.add(sla(100L));
        codes.get(0).setDefaultSlaId(100L); // 根节点配了
        // id=3 自己没配、id=2 也没配 → 沿链找到根节点的 100
        FeRsvSlaPolicy resolved = service.resolveSla(3L);
        assertNotNull(resolved);
        assertEquals(100L, resolved.getId());
    }

    @Test
    @DisplayName("配的策略已被删除时继续向上找，不当作没配")
    void resolveSlaSkipsDeletedPolicy() {
        // 删掉一条策略会让所有引用它的故障码突然失去时限，必须继续往上找
        buildThreeLevelTree();
        policies.add(sla(100L));
        codes.get(0).setDefaultSlaId(100L);
        codes.get(1).setDefaultSlaId(999L); // 指向不存在的策略
        assertEquals(100L, service.resolveSla(3L).getId());
    }

    @Test
    @DisplayName("全链都没配则返回 null")
    void resolveSlaNullWhenNoneConfigured() {
        buildThreeLevelTree();
        assertNull(service.resolveSla(3L));
    }

    @Test
    @DisplayName("faultCodeId 为 null 返回 null")
    void resolveSlaNullId() {
        assertNull(service.resolveSla(null));
    }

    // ===== 保存与删除 =====

    @Test
    @DisplayName("上级分类不能是自己")
    void saveRejectsSelfAsParent() {
        FeRsvFaultCode c = code(1L, 1L, "X");
        assertThrows(ServiceException.class, () -> service.save(c));
    }

    @Test
    @DisplayName("上级分类不能是自己的下级（成环）")
    void saveRejectsCycle() {
        buildThreeLevelTree();
        // 把根节点的父设成自己的孙子 id=3
        FeRsvFaultCode root = codes.get(0);
        root.setParentId(3L);
        assertThrows(ServiceException.class, () -> service.save(root));
    }

    @Test
    @DisplayName("编码为空被拒")
    void saveRejectsBlankCode() {
        FeRsvFaultCode c = code(null, null, "X");
        c.setCode("  ");
        assertThrows(ServiceException.class, () -> service.save(c));
    }

    @Test
    @DisplayName("名称为空被拒")
    void saveRejectsBlankName() {
        FeRsvFaultCode c = code(null, null, null);
        c.setCode("X");
        assertThrows(ServiceException.class, () -> service.save(c));
    }

    @Test
    @DisplayName("新增成功返回主键")
    void saveInserts() {
        FeRsvFaultCode c = code(null, null, "X");
        c.setCode("X");
        c.setName("新分类");
        assertNotNull(service.save(c));
    }

    @Test
    @DisplayName("有子分类时拒绝删除")
    void deleteRejectsWhenHasChildren() {
        buildThreeLevelTree();
        // 删掉根节点会让子树成孤儿，孤儿数据在报表里彻底消失，比拒绝删除更难发现
        assertThrows(ServiceException.class, () -> service.delete(1L));
    }

    @Test
    @DisplayName("叶子节点可删除")
    void deleteLeafOk() {
        buildThreeLevelTree();
        service.delete(3L);
        assertEquals(2, codes.size());
    }

    // ===== 知识库 =====

    @Test
    @DisplayName("按故障码取知识库，含祖先链上的条目")
    void listKbIncludesAncestors() {
        buildThreeLevelTree();
        kbList.add(kb(1L, 1L, "根类处理步骤"));  // 挂在根节点
        kbList.add(kb(2L, 3L, "具体故障处理"));  // 挂在叶子
        // 报修处理人遇到具体故障时，父类的通用步骤往往同样适用，
        // 只按当前码取会经常一条都查不到
        List<FeRsvKb> result = service.listKbForFault(3L, 10);
        assertEquals(2, result.size());
        assertEquals("具体故障处理", result.get(0).getTitle());
    }

    @Test
    @DisplayName("同一故障码的条目不重复")
    void listKbNoDuplicates() {
        buildThreeLevelTree();
        kbList.add(kb(1L, 1L, "A"));
        kbList.add(kb(2L, 1L, "B"));
        // seen 集合去重：祖先链走两轮时同一 id 可能被取到两次
        List<FeRsvKb> result = service.listKbForFault(3L, 10);
        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("limit 生效")
    void listKbRespectsLimit() {
        buildThreeLevelTree();
        for (long i = 1; i <= 5; i++) {
            kbList.add(kb(i, 1L, "条目" + i));
        }
        assertEquals(2, service.listKbForFault(3L, 2).size());
    }

    @Test
    @DisplayName("浏览与有用计数累加")
    void kbCountersIncrement() {
        kbList.add(kb(1L, 1L, "A"));
        service.viewKb(1L);
        service.markHelpful(1L);
        assertEquals(1, kbList.get(0).getViewCount());
        assertEquals(1, kbList.get(0).getHelpfulCount());
    }

    @Test
    @DisplayName("主键为 null 时计数不报错")
    void kbCountersNullIdSafe() {
        kbList.add(kb(1L, 1L, "A"));
        service.viewKb(null);
        service.markHelpful(null);
        assertEquals(0, kbList.get(0).getViewCount());
    }

    @Test
    @DisplayName("知识库标题为空被拒")
    void saveKbRejectsBlankTitle() {
        FeRsvKb kb = new FeRsvKb();
        kb.setTitle("  ");
        assertThrows(ServiceException.class, () -> service.saveKb(kb));
    }

    @Test
    @DisplayName("正文为空允许保存（现实中大量条目就是一句话）")
    void saveKbAllowsEmptyContent() {
        FeRsvKb kb = new FeRsvKb();
        kb.setTitle("重启试试");
        kb.setContent(null);
        assertNotNull(service.saveKb(kb));
    }

    private void buildThreeLevelTree() {
        codes.add(code(1L, null, "空调"));
        codes.add(code(2L, 1L, "制冷异常"));
        codes.add(code(3L, 2L, "不制冷"));
    }

    private FeRsvFaultCode code(Long id, Long parentId, String name) {
        FeRsvFaultCode c = new FeRsvFaultCode();
        c.setId(id);
        c.setParentId(parentId);
        c.setCode(name == null ? "X" : "C" + id);
        c.setName(name);
        c.setStatus("0");
        c.setDelFlag("0");
        return c;
    }

    private FeRsvSlaPolicy sla(Long id) {
        FeRsvSlaPolicy p = new FeRsvSlaPolicy();
        p.setId(id);
        p.setCode("SLA" + id);
        p.setResolveMin(240);
        return p;
    }

    private FeRsvKb kb(Long id, Long faultCodeId, String title) {
        FeRsvKb k = new FeRsvKb();
        k.setId(id);
        k.setFaultCodeId(faultCodeId);
        k.setTitle(title);
        k.setViewCount(0);
        k.setHelpfulCount(0);
        k.setStatus("0");
        k.setDelFlag("0");
        return k;
    }

    private class StubFaultCodeRepository implements FeRsvFaultCodeRepository {

        @Override
        public List<FeRsvFaultCode> listAll() {
            return new ArrayList<>(codes);
        }

        @Override
        public List<FeRsvFaultCode> listByParentId(Long parentId) {
            return codes.stream().filter(c -> c.getParentId() == null
                    ? parentId == null : c.getParentId().equals(parentId)).toList();
        }

        @Override
        public List<Long> listAncestorIds(Long id) {
            return service.listAncestors(id).stream().map(FeRsvFaultCode::getId).toList();
        }

        @Override
        public FeRsvFaultCode selectById(Long id) {
            return codes.stream().filter(c -> c.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public FeRsvFaultCode selectByCode(String code) {
            return codes.stream().filter(c -> code.equals(c.getCode())).findFirst().orElse(null);
        }

        @Override
        public Long insert(FeRsvFaultCode faultCode) {
            if (faultCode.getId() == null) {
                faultCode.setId((long) (codes.size() + 100));
            }
            codes.add(faultCode);
            return faultCode.getId();
        }

        @Override
        public int update(FeRsvFaultCode faultCode) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return codes.removeIf(c -> c.getId().equals(id)) ? 1 : 0;
        }

        @Override
        public boolean hasChildren(Long parentId) {
            return codes.stream().anyMatch(c -> parentId.equals(c.getParentId()));
        }
    }

    private class StubKbRepository implements FeRsvKbRepository {

        @Override
        public FeRsvKb selectById(Long id) {
            return kbList.stream().filter(k -> k.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<FeRsvKb> listByFaultCode(Long faultCodeId, int limit) {
            return kbList.stream()
                    .filter(k -> faultCodeId.equals(k.getFaultCodeId()))
                    .limit(limit)
                    .toList();
        }

        @Override
        public IPage<FeRsvKb> selectPage(IPage<FeRsvKb> page, Long faultCodeId, String status, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public Long insert(FeRsvKb kb) {
            if (kb.getId() == null) {
                kb.setId((long) (kbList.size() + 100));
            }
            kbList.add(kb);
            return kb.getId();
        }

        @Override
        public int update(FeRsvKb kb) {
            return 1;
        }

        @Override
        public int increaseViewCount(Long id) {
            FeRsvKb k = selectById(id);
            if (k == null) {
                return 0;
            }
            k.setViewCount(k.getViewCount() + 1);
            return 1;
        }

        @Override
        public int increaseHelpfulCount(Long id) {
            FeRsvKb k = selectById(id);
            if (k == null) {
                return 0;
            }
            k.setHelpfulCount(k.getHelpfulCount() + 1);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return kbList.removeIf(k -> k.getId().equals(id)) ? 1 : 0;
        }
    }

    private class StubSlaRepository implements FeRsvSlaPolicyRepository {

        @Override
        public FeRsvSlaPolicy resolveEffective(Long serviceId, String priority) {
            return policies.isEmpty() ? null : policies.get(0);
        }

        @Override
        public FeRsvSlaPolicy selectById(Long id) {
            return policies.stream().filter(p -> p.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<FeRsvSlaPolicy> listByServiceId(Long serviceId) {
            return new ArrayList<>(policies);
        }

        @Override
        public IPage<FeRsvSlaPolicy> selectPage(IPage<FeRsvSlaPolicy> page,
                                                Long serviceId, String status, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public Long insert(FeRsvSlaPolicy policy) {
            policies.add(policy);
            return policy.getId();
        }

        @Override
        public int update(FeRsvSlaPolicy policy) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return policies.removeIf(p -> p.getId().equals(id)) ? 1 : 0;
        }

        @Override
        public boolean existsByCode(String code, Long excludeId) {
            return policies.stream().anyMatch(p -> code.equals(p.getCode())
                    && (excludeId == null || !excludeId.equals(p.getId())));
        }
    }
}
