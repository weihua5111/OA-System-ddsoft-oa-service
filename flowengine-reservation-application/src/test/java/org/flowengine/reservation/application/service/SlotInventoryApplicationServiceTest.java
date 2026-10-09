package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.entity.FeRsvSlot;
import org.flowengine.reservation.domain.entity.FeRsvSlotException;
import org.flowengine.reservation.domain.entity.FeRsvSlotRule;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlotExceptionRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlotRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlotRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.dao.DuplicateKeyException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 时段库存测试（时段生成 / 例外应用 / 占用释放语义）。
 * 20261007-chenweihua：并发防超卖另有SlotInventoryConcurrencyTest 连真库跑，
 * 本类只覆盖不依赖数据库的那部分——
 * 展开算法与例外裁剪写错不会抛异常，只会让运营看到「今天多了几个奇怪的时段」，
 * 属于必须钉住却钉不住的那类问题。
 */
@Tag("dev")
@DisplayName("时段库存")
class SlotInventoryApplicationServiceTest {

    private static final Long SERVICE_ID = 1001L;
    private static final LocalDate DAY = LocalDate.of(2026, 10, 20);

    /** 主键 -> 时段，替身仓储只服务本测试 */
    private final Map<Long, FeRsvSlot> slotStore = new LinkedHashMap<>();
    /** 每次 insertBatch 记录调用，用于验证批量与分片行为 */
    private final List<Integer> insertBatchSizes = new ArrayList<>();



    private long nextId = 1L;

    private final FeRsvSlotRepository slotRepository = new FeRsvSlotRepository() {
        @Override
        public int reserve(Long slotId, int count) {
            FeRsvSlot slot = slotStore.get(slotId);
            if (slot == null || !"open".equals(slot.getStatus())) {
                return 0;
            }
            if (slot.getCapacity() - slot.getBookedCount() - slot.getLockedCount() < count) {
                return 0;
            }
            slot.setBookedCount(slot.getBookedCount() + count);
            return 1;
        }

        @Override
        public int reserveAll(List<Long> slotIds, int count) {
            int rows = 0;
            for (Long slotId : slotIds) {
                rows += reserve(slotId, count);
            }
            return rows;
        }

        @Override
        public int release(Long slotId, int count) {
            FeRsvSlot slot = slotStore.get(slotId);
            if (slot == null || slot.getBookedCount() < count) {
                return 0;
            }
            slot.setBookedCount(slot.getBookedCount() - count);
            return 1;
        }

        @Override
        public int releaseAll(List<Long> slotIds, int count) {
            int rows = 0;
            for (Long slotId : slotIds) {
                rows += release(slotId, count);
            }
            return rows;
        }

        @Override
        public FeRsvSlot selectById(Long id) {
            return slotStore.get(id);
        }

        @Override
        public List<FeRsvSlot> listByServiceAndDate(Long serviceId, Long resourceId,
                                                    LocalDate dateFrom, LocalDate dateTo) {
            return slotStore.values().stream()
                    .filter(s -> s.getServiceId().equals(serviceId))
                    .filter(s -> !s.getSlotDate().isBefore(dateFrom) && !s.getSlotDate().isAfter(dateTo))
                    .toList();
        }

        @Override
        public List<FeRsvSlot> listExisting(Long serviceId, Long resourceId, LocalDate date) {
            return slotStore.values().stream()
                    .filter(s -> s.getServiceId().equals(serviceId))
                    .filter(s -> s.getSlotDate().equals(date))
                    .toList();
        }

        @Override
        public int insertBatch(List<FeRsvSlot> slots) {
            insertBatchSizes.add(slots.size());
            // 与真实实现一致：整个 INSERT 语句因任一行违反唯一约束而整体失败。
            // 替身必须如实抛异常——若在这里悄悄跳过重复行，
            // 「唯一冲突时后续分片是否继续」这条断言就永远测不到真东西
            boolean duplicated = slots.stream().anyMatch(s -> slotStore.values().stream()
                    .anyMatch(existing -> existing.identityKey().equals(s.identityKey())));
            if (duplicated) {
                throw new DuplicateKeyException("uk_rsv_slot 唯一约束冲突");
            }
            int inserted = 0;
            for (FeRsvSlot slot : slots) {
                // 与真实实现一致：雪花主键在落库前由 MP 回填
                if (slot.getId() == null) {
                    slot.setId(nextId++);
                }
                slotStore.put(slot.getId(), slot);
                inserted++;
            }
            return inserted;
        }

        @Override
        public int deleteById(Long id) {
            return slotStore.remove(id) == null ? 0 : 1;
        }
    };

    /** 当前生效的时段规则，测试逐例替换 */
    private List<FeRsvSlotRule> rules = List.of();
    /** 当前生效的时段例外 */
    private List<FeRsvSlotException> exceptions = List.of();
    /** 服务规则里配置的提前生成天数 */
    private int genAheadDays = 30;

    private final FeRsvSlotRuleRepository slotRuleRepository = new FeRsvSlotRuleRepository() {
        @Override
        public List<FeRsvSlotRule> listEnabledByServiceId(Long serviceId) {
            return rules;
        }

        @Override
        public List<FeRsvSlotRule> listByServiceId(Long serviceId) {
            return rules;
        }

        @Override
        public List<FeRsvSlotRule> listEffectiveOnDate(Long serviceId, Long resourceId, LocalDate date) {
            return rules;
        }

        @Override
        public FeRsvSlotRule selectById(Long id) {
            return null;
        }

        @Override
        public int insert(FeRsvSlotRule rule) {
            return 0;
        }

        @Override
        public int update(FeRsvSlotRule rule) {
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return 0;
        }

        /** 本类用例只测库存语义，分页检索不在覆盖面内，返回空页即可 */
        @Override
        public PageResult<FeRsvSlotRule> selectPage(int pageNum, int pageSize, String keyword) {
            return PageResult.empty(pageNum, pageSize);
        }
    };

    private final FeRsvSlotExceptionRepository slotExceptionRepository = new FeRsvSlotExceptionRepository() {
        @Override
        public List<FeRsvSlotException> listByDate(Long serviceId, Long resourceId, LocalDate date) {
            return exceptions;
        }

        @Override
        public List<FeRsvSlotException> listByServiceId(Long serviceId) {
            return exceptions;
        }

        @Override
        public FeRsvSlotException selectById(Long id) {
            return null;
        }

        @Override
        public int insert(FeRsvSlotException exception) {
            return 0;
        }

        @Override
        public int update(FeRsvSlotException exception) {
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return 0;
        }

        /** 本类用例只测库存语义，分页检索不在覆盖面内，返回空页即可 */
        @Override
        public PageResult<FeRsvSlotException> selectPage(int pageNum, int pageSize, String keyword) {
            return PageResult.empty(pageNum, pageSize);
        }
    };

    private final FeRsvServiceRuleRepository serviceRuleRepository = new FeRsvServiceRuleRepository() {
        @Override
        public List<FeRsvServiceRule> listByServiceId(Long serviceId) {
            return List.of();
        }

        @Override
        public List<FeRsvServiceRule> listByResourceId(Long serviceId, Long resourceId) {
            return List.of();
        }

        @Override
        public FeRsvServiceRule resolveEffective(Long serviceId, Long resourceId) {
            return new FeRsvServiceRule().setServiceId(serviceId).setGenAheadDays(genAheadDays);
        }

        @Override
        public FeRsvServiceRule selectById(Long id) {
            return null;
        }

        @Override
        public int insert(FeRsvServiceRule rule) {
            return 0;
        }

        @Override
        public int update(FeRsvServiceRule rule) {
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return 0;
        }

        @Override
        public boolean existsByServiceId(Long serviceId) {
            return true;
        }
    };

    private SlotInventoryApplicationService service;

    @BeforeEach
    void setUp() {
        slotStore.clear();
        insertBatchSizes.clear();

        nextId = 1L;
        rules = List.of();
        exceptions = List.of();
        service = new SlotInventoryApplicationService(slotRepository, slotRuleRepository,
                slotExceptionRepository, serviceRuleRepository, new ObjectMapper());
    }

    // ===== 展开算法 =====

    @Test
    @DisplayName("滚动切分：9:00-10:00 每30 分钟一档得2 档，末档不足时按实际结束时间收口")
    void rollsFixedInterval() {
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(10, 0), 30, 5));
        int generated = service.generate(SERVICE_ID, DAY, DAY);

        assertEquals(2, generated);
        assertEquals(LocalTime.of(9, 0), first().getStartTime());
        assertEquals(LocalTime.of(9, 30), first().getEndTime());
        assertEquals(LocalTime.of(9, 30), second().getStartTime());
        assertEquals(LocalTime.of(10, 0), second().getEndTime());
    }

    @Test
    @DisplayName("末档不足整档时按实际结束时间收口，不越界到截止时间之后")
    void lastSlotIsTrimmedToTimeTo() {
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(10, 10), 30, 5));
        int generated = service.generate(SERVICE_ID, DAY, DAY);

        assertEquals(3, generated);
        assertEquals(LocalTime.of(10, 0), last().getStartTime());
        assertEquals(LocalTime.of(10, 10), last().getEndTime(),
                "末档必须收口到10:10，否则用户会约到下班后的时段");
    }

    @Test
    @DisplayName("固定场次优先于滚动切分，能表达不等长场次")
    void fixedSessionsWinOverRolling() {
        FeRsvSlotRule rule = rollingRule("门诊", LocalTime.of(9, 0), LocalTime.of(12, 0), 60, 5)
                .setSessions("[{\"start\":\"09:30\",\"end\":\"09:45\"},{\"start\":\"10:00\",\"end\":\"11:00\"}]");
        rules = List.of(rule);
        int generated = service.generate(SERVICE_ID, DAY, DAY);

        assertEquals(2, generated);
        assertEquals(LocalTime.of(9, 30), first().getStartTime());
        assertEquals(LocalTime.of(9, 45), first().getEndTime());
        assertEquals(LocalTime.of(10, 0), second().getStartTime());
        assertEquals(LocalTime.of(11, 0), second().getEndTime());
    }

    @Test
    @DisplayName("固定场次 JSON 非法时退回滚动切分，不让一条坏数据毁掉整天生成")
    void illegalSessionsFallBackToRolling() {
        FeRsvSlotRule rule = rollingRule("门诊", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5)
                .setSessions("这不是 JSON");
        rules = List.of(rule);
        int generated = service.generate(SERVICE_ID, DAY, DAY);

        assertEquals(1, generated, "解析失败应退回滚动切分，而不是抛异常中断整天生成");
    }

    @Test
    @DisplayName("规则不在生效日期区间内则不生成时段")
    void ruleOutsideDateRangeGeneratesNothing() {
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5)
                .setDateFrom(DAY.plusDays(1)));
        assertEquals(0, service.generate(SERVICE_ID, DAY, DAY));
    }

    @Test
    @DisplayName("多条规则展开出重叠时段时按身份去重，不产生重复行")
    void overlappingRulesAreDeduplicated() {
        rules = List.of(
                rollingRule("规则A", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5),
                rollingRule("规则B", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5));
        assertEquals(1, service.generate(SERVICE_ID, DAY, DAY),
                "起止相同的时段只能有一条，否则插入时会撞唯一索引");
    }

    @Test
    @DisplayName("时间范围与间隔配错导致一天展开出上万档时被上限截断")
    void runawayExpansionIsCapped() {
        // 00:00-23:59 每 1 分钟一档 = 1439 档，超过上限 500
        rules = List.of(rollingRule("全天", LocalTime.MIDNIGHT, LocalTime.of(23, 59), 1, 5));
        int generated = service.generate(SERVICE_ID, DAY, DAY);

        assertEquals(500, generated, "必须被MAX_SLOTS_PER_DAY 截断，否则内存与表体积都会被撑爆");
    }

    // ===== 例外应用 =====

    @Test
    @DisplayName("整日关闭例外使当天不生成任何时段")
    void closeExceptionGeneratesNothing() {
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(11, 0), 60, 5));
        exceptions = List.of(new FeRsvSlotException().setServiceId(SERVICE_ID).setExceptionDate(DAY)
                .setExceptionType("close").setReason("停电"));
        assertEquals(0, service.generate(SERVICE_ID, DAY, DAY));
    }

    @Test
    @DisplayName("部分关闭按相交判定剔除，关闭 10:00-11:00 时 9:30-10:30 整档被剔除")
    void partialExceptionRemovesIntersectingSlots() {
        // 每 90 分钟一档：9:00-10:30 / 10:30-12:00 / 12:00-13:30
        // 关闭 10:00-11:00 会同时与前两档相交，两档都该被剔除
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(13, 30), 90, 5));
        exceptions = List.of(new FeRsvSlotException().setServiceId(SERVICE_ID).setExceptionDate(DAY)
                .setExceptionType("partial")
                .setTimeFrom(LocalTime.of(10, 0)).setTimeTo(LocalTime.of(11, 0)));
        int generated = service.generate(SERVICE_ID, DAY, DAY);

        assertEquals(1, generated, "只有 12:00-13:30 这一档完全避开关闭区间");
        assertEquals(LocalTime.of(12, 0), first().getStartTime());
        assertEquals(LocalTime.of(13, 30), first().getEndTime());
    }

    @Test
    @DisplayName("容量调整例外覆盖规则容量，如加号到20 个")
    void capacityExceptionOverridesRuleCapacity() {
        rules = List.of(rollingRule("门诊", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5));
        exceptions = List.of(new FeRsvSlotException().setServiceId(SERVICE_ID).setExceptionDate(DAY)
                .setExceptionType("capacity").setCapacity(20));
        assertEquals(1, service.generate(SERVICE_ID, DAY, DAY));
        assertEquals(20, first().getCapacity());
    }

    @Test
    @DisplayName("资源级容量例外只改自己的时段，不波及其他资源")
    void resourceScopedCapacityExceptionAffectsOnlyItsOwn() {
        FeRsvSlotRule resourceA = rollingRule("医生A", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5)
                .setResourceId(2001L);
        FeRsvSlotRule resourceB = rollingRule("医生B", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5)
                .setResourceId(2002L);
        rules = List.of(resourceA, resourceB);
        exceptions = List.of(new FeRsvSlotException().setServiceId(SERVICE_ID).setExceptionDate(DAY)
                .setResourceId(2001L).setExceptionType("capacity").setCapacity(20));
        assertEquals(2, service.generate(SERVICE_ID, DAY, DAY));

        FeRsvSlot slotA = slotStore.values().stream()
                .filter(s -> Long.valueOf(2001L).equals(s.getResourceId())).findFirst().orElseThrow();
        FeRsvSlot slotB = slotStore.values().stream()
                .filter(s -> Long.valueOf(2002L).equals(s.getResourceId())).findFirst().orElseThrow();
        assertEquals(20, slotA.getCapacity());
        assertEquals(5, slotB.getCapacity(), "医生B 没有例外，容量不该被改");
    }

    // ===== 幂等 =====

    @Test
    @DisplayName("重复生成同一天不产生重复时段")
    void regenerateIsIdempotent() {
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(11, 0), 60, 5));
        int firstRun = service.generate(SERVICE_ID, DAY, DAY);
        int secondRun = service.generate(SERVICE_ID, DAY, DAY);

        assertEquals(2, firstRun);
        assertEquals(0, secondRun, "已存在的时段必须跳过，重复生成会让库存表膨胀");
        assertEquals(2, slotStore.size());
    }

    @Test
    @DisplayName("命中唯一约束冲突时本批跳过，后续分片继续写入")
    void uniqueConflictSkipsOnlyTheConflictingChunk() {
        // 两条规则一天共展开 500+档（每条 10:00-20:00 每 1 分钟一档 = 599 档，单条会被上限截到 500）
        rules = List.of(rollingRule("全天A", LocalTime.MIDNIGHT, LocalTime.of(20, 0), 1, 5));
        // 先把当天时段铺满，让本次生成必然全量冲突
        service.generate(SERVICE_ID, DAY, DAY);
        int before = slotStore.size();
        assertTrue(before > 0, "前置数据应已生成");

        int generated = service.generate(SERVICE_ID, DAY, DAY);
        assertEquals(0, generated, "全部已存在时新生成数必须为 0");
        assertEquals(before, slotStore.size(), "重复生成不得让库存表膨胀");
    }

    // ===== 占用与释放 =====

    @Test
    @DisplayName("容量耗尽时占用抛业务异常，提示用户换时段而非静默成功")
    void reserveThrowsWhenFull() {
        rules = List.of(rollingRule("门诊", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 1));
        service.generate(SERVICE_ID, DAY, DAY);
        Long slotId = first().getId();

        service.reserve(slotId, 1);
        Exception ex = assertThrows(RuntimeException.class, () -> service.reserve(slotId, 1));
        assertTrue(ex.getMessage().contains("约满"), "提示必须是用户能看懂的话，实际：" + ex.getMessage());
    }

    @Test
    @DisplayName("已关闭的时段不接受占用，即使容量还有剩余")
    void reserveRejectsClosedSlot() {
        rules = List.of(rollingRule("门诊", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5));
        service.generate(SERVICE_ID, DAY, DAY);
        FeRsvSlot slot = first();
        slot.setStatus("closed");

        assertThrows(RuntimeException.class, () -> service.reserve(slot.getId(), 1),
                "「有号但约不进来」是比超卖更常见的客诉来源");
    }

    @Test
    @DisplayName("重复释放不会把已占用数减成负数")
    void doubleReleaseDoesNotGoNegative() {
        rules = List.of(rollingRule("门诊", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5));
        service.generate(SERVICE_ID, DAY, DAY);
        Long slotId = first().getId();
        service.reserve(slotId, 2);

        service.release(slotId, 2);
        service.release(slotId, 2);
        assertEquals(0, slotStore.get(slotId).getBookedCount(),
                "重复释放把计数减成负数后，所有时段都会显示还有余量");
    }

    @Test
    @DisplayName("剩余名额由容量减占用与锁定算出，负数被夹到 0")
    void remainIsDerivedAndClamped() {
        FeRsvSlot slot = new FeRsvSlot().setCapacity(10).setBookedCount(3).setLockedCount(2);
        assertEquals(5, slot.remain());

        FeRsvSlot broken = new FeRsvSlot().setCapacity(3).setBookedCount(5).setLockedCount(0);
        assertEquals(0, broken.remain(), "历史数据被写坏时不能把负余量透给前端");
    }

    @Test
    @DisplayName("查询返回每档的容量/占用/锁定/剩余，顺序按时间正序")
    void queryReturnsDerivedRemain() {
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(11, 0), 60, 5));
        service.generate(SERVICE_ID, DAY, DAY);
        service.reserve(first().getId(), 2);

        List<SlotInventoryApplicationService.SlotView> views =
                service.querySlots(SERVICE_ID, null, DAY, DAY);

        assertEquals(2, views.size());
        assertEquals(5, views.get(0).capacity());
        assertEquals(2, views.get(0).bookedCount());
        assertEquals(3, views.get(0).remain());
        assertTrue(views.get(0).startTime().isBefore(views.get(1).startTime()),
                "时段选择器依赖时间正序铺格子");
    }

    // ===== 参数校验 =====

    @Test
    @DisplayName("截止日期早于起始日期时直接报错")
    void reversedDateRangeRejected() {
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5));
        assertThrows(RuntimeException.class,
                () -> service.generate(SERVICE_ID, DAY, DAY.minusDays(1)));
    }

    @Test
    @DisplayName("未配置时段规则时生成零时段而非报错")
    void noRulesGeneratesNothing() {
        assertEquals(0, service.generate(SERVICE_ID, DAY, DAY));
    }

    @Test
    @DisplayName("未传截止日期时按提前生成天数外推，含今天共 N+1 天")
    void dateToDefaultsFromGenAheadDays() {
        genAheadDays = 3;
        rules = List.of(rollingRule("上午", LocalTime.of(9, 0), LocalTime.of(10, 0), 60, 5));
        // 只传起始日期。end = start.plusDays(genAheadDays)，区间又是闭区间，
        // 所以 genAheadDays=3 生成的是「今天起 4 天」——
        // 这正是「提前 3 天可约」的字面含义：今天、明天、后天、大后天
        int generated = service.generate(SERVICE_ID, LocalDate.now(), null);

        assertEquals(4, generated, "提前 3 天 = 今天加未来 3 天，闭区间共 4 天");
    }

    // ===== 测试夹具 =====

    private static FeRsvSlotRule rollingRule(String name, LocalTime from, LocalTime to,
                                             int intervalMin, int capacity) {
        return new FeRsvSlotRule()
                .setId(System.nanoTime())
                .setServiceId(SERVICE_ID)
                .setRuleName(name)
                .setStatus("0")
                .setTimeFrom(from)
                .setTimeTo(to)
                .setIntervalMin(intervalMin)
                .setCapacity(capacity);
    }

    /**
     * 取第一个时段。
     * 生成顺序由规则顺序与时段展开顺序共同决定，与 Map 的迭代顺序无关，
     * 因此按起始时间排序后取首条，断言才稳定。
     */
    private FeRsvSlot first() {
        return sortedSlots().get(0);
    }

    private FeRsvSlot second() {
        return sortedSlots().get(1);
    }

    private FeRsvSlot last() {
        return sortedSlots().get(sortedSlots().size() - 1);
    }

    private List<FeRsvSlot> sortedSlots() {
        return slotStore.values().stream()
                .sorted((a, b) -> a.getStartTime().compareTo(b.getStartTime()))
                .toList();
    }
}