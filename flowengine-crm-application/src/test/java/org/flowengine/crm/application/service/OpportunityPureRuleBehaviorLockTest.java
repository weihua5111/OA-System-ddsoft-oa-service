package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.OpportunityCmd;
import org.flowengine.crm.application.cmd.OpportunityConvertCmd;
import org.flowengine.crm.application.cmd.OpportunityTransferCmd;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.domain.query.OpportunityQuery;
import org.flowengine.crm.domain.repository.FeCrmOpportunityRepository;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 商机纯规则的行为锁定测试（重构前先写先绿）。
 *
 * <p>锁定对象是 OpportunityApplicationService 里不依赖仓储/登录态的规则
 * 在公共入口上的<b>当前</b>表现：阶段/状态白名单的校验顺序与文案、创建缺省、
 * 编辑的补丁语义、转订单守卫（含未知码与空状态）、置赢单三字段联动、转移留痕。
 * 规则搬进 FeCrmOpportunity 后本文件一行不改，仍须全绿。
 *
 * <p>商机仓储用内存替身，订单服务用 Mockito 桩（只锁转单守卫与置赢单，不锁订单创建），
 * 登录态用 LoginHelper 静态桩。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class OpportunityPureRuleBehaviorLockTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OPP_ID = 100L;
    private static final Long ORDER_ID = 555L;

    private final InMemoryOpportunityRepository opportunityRepository = new InMemoryOpportunityRepository();

    @Mock
    private OrderApplicationService orderApplicationService;

    private OpportunityApplicationService service() {
        return new OpportunityApplicationService(opportunityRepository, orderApplicationService, null);
    }

    private static void asLogin(Long userId, Long deptId, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            String method = invocation.getMethod().getName();
            switch (method) {
                case "isSuperAdmin":
                    return false;
                case "getUserId":
                    return userId;
                case "getDeptId":
                    return deptId;
                case "getNickName":
                    return userId == null ? null : "张三";
                case "getUsername":
                    return userId == null ? null : "zhangsan";
                default:
                    return null;
            }
        })) {
            action.run();
        }
    }

    /** 内存替身：按端口注释实现逻辑删除与批量查保持入参顺序 */
    private static final class InMemoryOpportunityRepository implements FeCrmOpportunityRepository {
        private final Map<Long, FeCrmOpportunity> store = new LinkedHashMap<>();
        private long seq = 9000L;

        @Override
        public FeCrmOpportunity selectById(Long id) {
            return store.get(id);
        }

        @Override
        public List<FeCrmOpportunity> selectByIds(List<Long> ids) {
            List<FeCrmOpportunity> result = new ArrayList<>();
            for (Long id : ids) {
                FeCrmOpportunity row = store.get(id);
                if (row != null) {
                    result.add(row);
                }
            }
            return result;
        }

        @Override
        public PageResult<FeCrmOpportunity> selectPage(int pageNum, int pageSize, OpportunityQuery query) {
            throw new UnsupportedOperationException("分页不在本组用例路径上");
        }

        @Override
        public List<FeCrmOpportunity> selectList(OpportunityQuery query) {
            return new ArrayList<>(store.values());
        }

        @Override
        public Long insert(FeCrmOpportunity entity) {
            if (entity.getId() == null) {
                entity.setId(++seq);
            }
            store.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FeCrmOpportunity entity) {
            store.put(entity.getId(), entity);
            return 1;
        }

        @Override
        public int updateBatch(List<FeCrmOpportunity> entities) {
            entities.forEach(this::update);
            return entities.size();
        }

        @Override
        public int deleteById(Long id) {
            return store.remove(id) == null ? 0 : 1;
        }

        @Override
        public int updateTopFlag(List<Long> ids, String flag) {
            ids.forEach(id -> {
                FeCrmOpportunity row = store.get(id);
                if (row != null) {
                    row.setIsTop(flag);
                }
            });
            return ids.size();
        }
    }

    /** 库里一条正常的「我的商机」：进行中、初步洽谈 */
    private FeCrmOpportunity seed() {
        FeCrmOpportunity opportunity = new FeCrmOpportunity()
                .setId(OPP_ID)
                .setOppNo("OPP100")
                .setOppName("测试商机")
                .setCustomerId(10L)
                .setCustomerName("测试客户")
                .setAmount(new BigDecimal("1000"))
                .setStage("initial")
                .setProbability(20)
                .setStatus("open")
                .setProducts("[]")
                .setTeam("[]")
                .setOwnerId(ME)
                .setOwnerName("张三")
                .setDeptId(MY_DEPT)
                .setRemark("原备注")
                .setDelFlag("0")
                .setVersion(0);
        opportunityRepository.insert(opportunity);
        return opportunity;
    }

    private OpportunityCmd createCmd(String name) {
        OpportunityCmd cmd = new OpportunityCmd();
        cmd.setOppName(name);
        cmd.setCustomerId(10L);
        cmd.setOwnerId(ME);
        return cmd;
    }

    private static String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 创建：入口校验顺序 ----------

    @Test
    void 创建_空命令_报商机信息不能为空() {
        assertEquals("商机信息不能为空", messageOf(() -> service().create(null)));
    }

    @Test
    void 创建_空白名称_报商机名称不能为空() {
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机名称不能为空", messageOf(() -> service().create(createCmd("   ")))));
    }

    @Test
    void 创建_未指定客户_报所属客户不能为空() {
        OpportunityCmd cmd = createCmd("无客户商机");
        cmd.setCustomerId(null);
        asLogin(ME, MY_DEPT, () ->
                assertEquals("所属客户不能为空", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_未指定负责人_报负责人不能为空() {
        OpportunityCmd cmd = createCmd("无负责人商机");
        cmd.setOwnerId(null);
        asLogin(ME, MY_DEPT, () ->
                assertEquals("负责人不能为空", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_名称与客户同时缺_先报名称() {
        OpportunityCmd cmd = createCmd("   ");
        cmd.setCustomerId(null);
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机名称不能为空", messageOf(() -> service().create(cmd))));
    }

    // ---------- 创建：缺省与白名单 ----------

    @Test
    void 创建_未传可选字段_落既定缺省() {
        asLogin(ME, MY_DEPT, () -> {
            Long id = service().create(createCmd("缺省商机"));
            FeCrmOpportunity saved = opportunityRepository.selectById(id);
            assertTrue(saved.getOppNo().startsWith("OPP"));
            assertEquals(BigDecimal.ZERO, saved.getAmount());
            assertEquals("initial", saved.getStage());
            assertEquals(0, saved.getProbability());
            assertEquals("open", saved.getStatus());
            assertEquals("[]", saved.getProducts());
            assertEquals("[]", saved.getTeam());
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getVersion());
            assertEquals(ME, saved.getCreateBy());
            assertEquals(ME, saved.getUpdateBy());
        });
    }

    @Test
    void 创建_非法阶段_文案逐字带原始值() {
        OpportunityCmd cmd = createCmd("非法阶段");
        cmd.setStage("bogus");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("销售阶段取值非法：bogus", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_阶段与状态同时非法_先报阶段() {
        OpportunityCmd cmd = createCmd("非法枚举");
        cmd.setStage("bogus");
        cmd.setStatus("bogus");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("销售阶段取值非法：bogus", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_非法状态_文案逐字带原始值() {
        OpportunityCmd cmd = createCmd("非法状态");
        cmd.setStatus("bogus");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机状态取值非法：bogus", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_合法阶段状态_原样落库() {
        OpportunityCmd cmd = createCmd("合法枚举");
        cmd.setStage("quote");
        cmd.setStatus("won");
        asLogin(ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            FeCrmOpportunity saved = opportunityRepository.selectById(id);
            assertEquals("quote", saved.getStage());
            assertEquals("won", saved.getStatus());
        });
    }

    @Test
    void 创建_显式编号金额赢率_以入参为准() {
        OpportunityCmd cmd = createCmd("显式商机");
        cmd.setOppNo("OPP-CUSTOM");
        cmd.setAmount(new BigDecimal("8888.88"));
        cmd.setProbability(80);
        asLogin(ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            FeCrmOpportunity saved = opportunityRepository.selectById(id);
            assertEquals("OPP-CUSTOM", saved.getOppNo());
            assertEquals(new BigDecimal("8888.88"), saved.getAmount());
            assertEquals(80, saved.getProbability());
        });
    }

    @Test
    void 创建_产品明细传数组_序列化为JSON文本() {
        OpportunityCmd cmd = createCmd("带产品商机");
        cmd.setProducts(List.of(Map.of("productId", 1, "productName", "产品A")));
        asLogin(ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            String products = opportunityRepository.selectById(id).getProducts();
            assertTrue(products.startsWith("["));
            assertTrue(products.contains("\"productId\""));
            assertTrue(products.contains("产品A"));
        });
    }

    // ---------- 编辑：补丁语义与白名单 ----------

    @Test
    void 编辑_空id_报商机id不能为空() {
        assertEquals("商机 id 不能为空", messageOf(() -> service().update(null)));
        assertEquals("商机 id 不能为空", messageOf(() -> service().update(new OpportunityCmd())));
    }

    @Test
    void 编辑_不存在_报商机不存在或已删除() {
        OpportunityCmd cmd = new OpportunityCmd();
        cmd.setId(OPP_ID);
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机不存在或已删除", messageOf(() -> service().update(cmd))));
    }

    @Test
    void 编辑_未传字段_沿用原值() {
        seed();
        OpportunityCmd cmd = new OpportunityCmd();
        cmd.setId(OPP_ID);
        asLogin(ME, MY_DEPT, () -> service().update(cmd));
        FeCrmOpportunity saved = opportunityRepository.selectById(OPP_ID);
        assertEquals("测试商机", saved.getOppName());
        assertEquals(new BigDecimal("1000"), saved.getAmount());
        assertEquals("initial", saved.getStage());
        assertEquals(20, saved.getProbability());
        assertEquals("open", saved.getStatus());
        assertEquals("[]", saved.getProducts());
        assertEquals("[]", saved.getTeam());
        assertEquals("原备注", saved.getRemark());
        assertEquals(ME, saved.getOwnerId());
        assertEquals(ME, saved.getUpdateBy());
    }

    @Test
    void 编辑_空白阶段_沿用原阶段() {
        seed();
        OpportunityCmd cmd = new OpportunityCmd();
        cmd.setId(OPP_ID);
        cmd.setStage("   ");
        asLogin(ME, MY_DEPT, () -> service().update(cmd));
        assertEquals("initial", opportunityRepository.selectById(OPP_ID).getStage());
    }

    @Test
    void 编辑_非法阶段_文案逐字() {
        seed();
        OpportunityCmd cmd = new OpportunityCmd();
        cmd.setId(OPP_ID);
        cmd.setStage("bogus");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("销售阶段取值非法：bogus", messageOf(() -> service().update(cmd))));
    }

    @Test
    void 编辑_非法状态_文案逐字() {
        seed();
        OpportunityCmd cmd = new OpportunityCmd();
        cmd.setId(OPP_ID);
        cmd.setStatus("bogus");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机状态取值非法：bogus", messageOf(() -> service().update(cmd))));
    }

    @Test
    void 编辑_传新值_覆盖旧值() {
        seed();
        OpportunityCmd cmd = new OpportunityCmd();
        cmd.setId(OPP_ID);
        cmd.setAmount(new BigDecimal("2000"));
        cmd.setStage("quote");
        cmd.setProbability(80);
        cmd.setStatus("won");
        asLogin(ME, MY_DEPT, () -> service().update(cmd));
        FeCrmOpportunity saved = opportunityRepository.selectById(OPP_ID);
        assertEquals(new BigDecimal("2000"), saved.getAmount());
        assertEquals("quote", saved.getStage());
        assertEquals(80, saved.getProbability());
        assertEquals("won", saved.getStatus());
    }

    // ---------- 删除：已转订单守卫 ----------

    @Test
    void 删除_已转订单_报不允许删除() {
        seed();
        when(orderApplicationService.existsByOpportunity(OPP_ID)).thenReturn(true);
        asLogin(ME, MY_DEPT, () ->
                assertEquals("该商机已转订单，不允许删除", messageOf(() -> service().remove(OPP_ID))));
    }

    @Test
    void 删除_未转订单_放行() {
        seed();
        when(orderApplicationService.existsByOpportunity(OPP_ID)).thenReturn(false);
        asLogin(ME, MY_DEPT, () -> service().remove(OPP_ID));
        assertNull(opportunityRepository.selectById(OPP_ID));
    }

    // ---------- 转移：留痕与补丁 ----------

    @Test
    void 转移_空命令或空归属人_报转移目标负责人不能为空() {
        assertEquals("转移目标负责人不能为空", messageOf(() -> service().transfer(OPP_ID, null)));
        assertEquals("转移目标负责人不能为空",
                messageOf(() -> service().transfer(OPP_ID, new OpportunityTransferCmd())));
    }

    @Test
    void 转移_有备注_追加转交留痕() {
        seed();
        OpportunityTransferCmd cmd = new OpportunityTransferCmd();
        cmd.setOwnerId(8002L);
        cmd.setReason("客户交接");
        asLogin(ME, MY_DEPT, () -> service().transfer(OPP_ID, cmd));
        FeCrmOpportunity saved = opportunityRepository.selectById(OPP_ID);
        assertEquals(8002L, saved.getOwnerId());
        assertEquals("原备注\n[转交] 客户交接", saved.getRemark());
    }

    @Test
    void 转移_空备注_留痕即备注() {
        FeCrmOpportunity seeded = seed();
        seeded.setRemark(null);
        OpportunityTransferCmd cmd = new OpportunityTransferCmd();
        cmd.setOwnerId(8002L);
        cmd.setReason("客户交接");
        asLogin(ME, MY_DEPT, () -> service().transfer(OPP_ID, cmd));
        assertEquals("[转交] 客户交接", opportunityRepository.selectById(OPP_ID).getRemark());
    }

    @Test
    void 转移_空白原因_不动备注() {
        seed();
        OpportunityTransferCmd cmd = new OpportunityTransferCmd();
        cmd.setOwnerId(8002L);
        cmd.setReason("   ");
        asLogin(ME, MY_DEPT, () -> service().transfer(OPP_ID, cmd));
        assertEquals("原备注", opportunityRepository.selectById(OPP_ID).getRemark());
    }

    @Test
    void 转移_未传名称部门_沿用原值() {
        seed();
        OpportunityTransferCmd cmd = new OpportunityTransferCmd();
        cmd.setOwnerId(8002L);
        asLogin(ME, MY_DEPT, () -> service().transfer(OPP_ID, cmd));
        FeCrmOpportunity saved = opportunityRepository.selectById(OPP_ID);
        assertEquals("张三", saved.getOwnerName());
        assertEquals(MY_DEPT, saved.getDeptId());
    }

    // ---------- 转订单：守卫与置赢单 ----------

    @Test
    void 转订单_赢单状态_报不允许转订单带中文名() {
        FeCrmOpportunity seeded = seed();
        seeded.setStatus("won");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机当前状态「赢单」不允许转订单",
                        messageOf(() -> service().toOrder(OPP_ID, null))));
    }

    @Test
    void 转订单_输单状态_报输单() {
        FeCrmOpportunity seeded = seed();
        seeded.setStatus("lost");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机当前状态「输单」不允许转订单",
                        messageOf(() -> service().toOrder(OPP_ID, null))));
    }

    @Test
    void 转订单_未知状态码_报错带原始码() {
        FeCrmOpportunity seeded = seed();
        seeded.setStatus("weird");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机当前状态「weird」不允许转订单",
                        messageOf(() -> service().toOrder(OPP_ID, null))));
    }

    @Test
    void 转订单_状态为空_报错带null字面量() {
        FeCrmOpportunity seeded = seed();
        seeded.setStatus(null);
        asLogin(ME, MY_DEPT, () ->
                assertEquals("商机当前状态「null」不允许转订单",
                        messageOf(() -> service().toOrder(OPP_ID, null))));
    }

    @Test
    void 转订单_进行中_置赢单并回填成交日期() {
        seed();
        when(orderApplicationService.createFromOpportunity(any(FeCrmOpportunity.class), any()))
                .thenReturn(ORDER_ID);
        asLogin(ME, MY_DEPT, () -> {
            Long orderId = service().toOrder(OPP_ID, new OpportunityConvertCmd());
            assertEquals(ORDER_ID, orderId);
        });
        FeCrmOpportunity saved = opportunityRepository.selectById(OPP_ID);
        assertEquals("won", saved.getStatus());
        assertEquals("won", saved.getStage());
        assertEquals(LocalDate.now(), saved.getActualCloseDate());
        assertEquals(ME, saved.getUpdateBy());
    }
}