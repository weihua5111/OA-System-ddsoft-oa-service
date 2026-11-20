package org.flowengine.indicator.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.indicator.application.support.IndAuditWriter;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndDeptStat;
import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.flowengine.indicator.domain.model.IndRealtimeItem;
import org.flowengine.indicator.domain.model.IndUnitIngest;
import org.flowengine.indicator.domain.repository.IndOpsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261115-chenweihua
 * 采集写服务单测（审计整改回归：M1 精确预载/批量、L1 yoy 舍入进位带、L2 空白名、L4 嵌套校验）。
 *
 * <p>为什么纯 Mockito 不起 Spring：被测的是校验与编排逻辑，仓储/审计/缓存全是端口，
 * mock 掉即可断言「拒绝了什么、调了什么、没调什么」；批量 SQL 原子性由字节码取证＋live 冒烟覆盖。
 * 缺陷先由独立审计＋源码核实（红），本测试编码修后期望（绿），属 TDD 适配口径。</p>
 */
@Tag("local")
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@DisplayName("采集写服务（审计整改 M1/L1/L2/L4 回归）")
class IndIngestServiceTest {

    @Mock
    private IndOpsRepository opsRepository;
    @Mock
    private IndCacheSupport cacheSupport;
    @Mock
    private IndAuditWriter auditWriter;
    @InjectMocks
    private IndIngestService service;

    @BeforeEach
    void setUp() {
        // 预载默认空（新增场景）、快照默认空数组、刷新默认回显入参；lenient：拒绝类用例不一定走到
        lenient().when(opsRepository.findRealtimeByIds(any())).thenReturn(List.of());
        lenient().when(auditWriter.snapshot(any())).thenReturn("[]");
        lenient().when(opsRepository.refreshHomeStat(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static IndRealtimeItem item(String id, Double value) {
        IndRealtimeItem it = new IndRealtimeItem();
        it.setId(id);
        it.setValue(value);
        return it;
    }

    private static IndRealtimeItem named(String id, String name, Double value) {
        IndRealtimeItem it = item(id, value);
        it.setName(name);
        return it;
    }

    private static IndRealtimeItem existing(String id, String name) {
        IndRealtimeItem it = named(id, name, 128.6);
        it.setUnit("万条");
        it.setYoy(12.4);
        return it;
    }

    private static IndHomeSummary stat(Integer total, Integer ingested) {
        IndHomeSummary s = new IndHomeSummary();
        s.setTotal(total);
        s.setIngested(ingested);
        return s;
    }

    private static IndDeptStat dept(String name, Integer ingested, Integer monitored) {
        IndDeptStat d = new IndDeptStat();
        d.setDept(name);
        d.setIngested(ingested);
        d.setMonitored(monitored);
        return d;
    }

    private static IndUnitIngest unit(String id, Integer total, Integer ingested) {
        IndUnitIngest u = new IndUnitIngest();
        u.setUnitId(id);
        u.setUnitName("单位" + id);
        u.setTotal(total);
        u.setIngested(ingested);
        return u;
    }

    private static ServiceException assert400(Executable exec) {
        ServiceException ex = assertThrows(ServiceException.class, exec);
        assertEquals(400, ex.getCode().intValue());
        return ex;
    }

    @Nested
    @DisplayName("实时值批量采集")
    class IngestRealtime {

        @Test
        @DisplayName("空批/null 拒绝 400")
        void emptyBatchRejected() {
            assert400(() -> service.ingestRealtime(null));
            assert400(() -> service.ingestRealtime(List.of()));
            verifyNoInteractions(opsRepository);
        }

        @Test
        @DisplayName("超过 500 条拒绝 400")
        void batchOver500Rejected() {
            List<IndRealtimeItem> items = new ArrayList<>();
            for (int i = 0; i < 501; i++) {
                items.add(item("B" + i, 1.0));
            }
            ServiceException ex = assert400(() -> service.ingestRealtime(items));
            assertTrue(ex.getMessage().contains("500"));
        }

        @Test
        @DisplayName("批内 id 重复拒绝 400")
        void duplicateIdRejected() {
            // 20261115-chenweihua 两条都带名称（新增合法），否则第一条先触发「新增须带名称」走不到重复检查
            ServiceException ex = assert400(() -> service.ingestRealtime(List.of(named("RT01", "甲", 1.0), named("RT01", "乙", 2.0))));
            assertTrue(ex.getMessage().contains("重复"));
        }

        @Test
        @DisplayName("null 采集项拒绝 400")
        void nullItemRejected() {
            assert400(() -> service.ingestRealtime(Arrays.asList(named("RT01", "甲", 1.0), null)));
        }

        @Test
        @DisplayName("空白 id 拒绝 400")
        void blankIdRejected() {
            assert400(() -> service.ingestRealtime(List.of(item("", 1.0))));
            assert400(() -> service.ingestRealtime(List.of(item(null, 1.0))));
        }

        @Test
        @DisplayName("id 超 32 字符拒绝 400")
        void idTooLongRejected() {
            assert400(() -> service.ingestRealtime(List.of(item("R".repeat(33), 1.0))));
        }

        @Test
        @DisplayName("value 缺失/超量程/非有限拒绝 400")
        void valueInvalidRejected() {
            assert400(() -> service.ingestRealtime(List.of(item("RT01", null))));
            assert400(() -> service.ingestRealtime(List.of(item("RT01", 1e14))));
            assert400(() -> service.ingestRealtime(List.of(item("RT01", -1e14))));
            assert400(() -> service.ingestRealtime(List.of(item("RT01", Double.NaN))));
        }

        @Test
        @DisplayName("L1：yoy=1e5 拒绝 400（numeric(9,4) 溢出）")
        void yoyAt1e5Rejected() {
            IndRealtimeItem it = item("RT01", 1.0);
            it.setYoy(100000.0);
            assert400(() -> service.ingestRealtime(List.of(it)));
        }

        @Test
        @DisplayName("L1：yoy=99999.99995 拒绝 400（舍入进位带，PG 4 位小数舍入后溢出）")
        void yoyRoundingBandRejected() {
            IndRealtimeItem it = item("RT01", 1.0);
            it.setYoy(99999.99995);
            assert400(() -> service.ingestRealtime(List.of(it)));
        }

        @Test
        @DisplayName("L1：yoy=99999.9999 上限值接受，单条 objectId 用 id")
        void yoyAtLimitAccepted() {
            when(opsRepository.findRealtimeByIds(any())).thenReturn(List.of(existing("RT01", "今日直采数据量")));
            IndRealtimeItem it = item("RT01", 2.0);
            it.setYoy(99999.9999);
            Map<String, Object> res = service.ingestRealtime(List.of(it));
            assertEquals(1, res.get("count"));
            verify(auditWriter).write(eq("实时值采集"), eq("realtime"), eq("RT01"), anyString(), anyString());
        }

        @Test
        @DisplayName("新增 id 缺名称拒绝 400（name 列 NOT NULL）")
        void newIdWithoutNameRejected() {
            ServiceException ex = assert400(() -> service.ingestRealtime(List.of(item("RT_NEW", 1.0))));
            assertTrue(ex.getMessage().contains("名称"));
        }

        @Test
        @DisplayName("L2：更新时 name 空白拒绝 400（不得清空既有名称）")
        void blankNameOnUpdateRejected() {
            when(opsRepository.findRealtimeByIds(any())).thenReturn(List.of(existing("RT01", "今日直采数据量")));
            IndRealtimeItem empty = item("RT01", 2.0);
            empty.setName("");
            assert400(() -> service.ingestRealtime(List.of(empty)));
            IndRealtimeItem spaces = item("RT01", 2.0);
            spaces.setName("   ");
            assert400(() -> service.ingestRealtime(List.of(spaces)));
        }

        @Test
        @DisplayName("名称超 64/单位超 16 拒绝 400")
        void nameUnitTooLongRejected() {
            assert400(() -> service.ingestRealtime(List.of(named("RT_NEW", "名".repeat(65), 1.0))));
            IndRealtimeItem it = named("RT_NEW", "新指标", 1.0);
            it.setUnit("u".repeat(17));
            assert400(() -> service.ingestRealtime(List.of(it)));
        }

        @Test
        @DisplayName("curve 非 24 点/含 null 拒绝 400")
        void curveInvalidRejected() {
            IndRealtimeItem it = named("RT_NEW", "新指标", 1.0);
            it.setCurve(new ArrayList<>(java.util.Collections.nCopies(23, 1.0)));
            assert400(() -> service.ingestRealtime(List.of(it)));
            List<Double> withNull = new ArrayList<>(java.util.Collections.nCopies(24, 1.0));
            withNull.set(5, null);
            it.setCurve(withNull);
            assert400(() -> service.ingestRealtime(List.of(it)));
        }

        @Test
        @DisplayName("M1：混合批按 id 精确预载＋批量 upsert，不触全表、不失效缓存")
        void mixedBatchHappyPath() {
            IndRealtimeItem old = existing("RT01", "今日直采数据量");
            when(opsRepository.findRealtimeByIds(List.of("RT01", "RT_NEW"))).thenReturn(List.of(old));
            IndRealtimeItem upd = item("RT01", 130.5);
            IndRealtimeItem add = named("RT_NEW", "新指标", 5.0);
            add.setUnit("万条");

            Map<String, Object> res = service.ingestRealtime(List.of(upd, add));

            assertEquals(2, res.get("count"));
            assertEquals(List.of("RT01", "RT_NEW"), res.get("ids"));
            // 精确预载：只查本批 id（M1 消除全表载入）
            verify(opsRepository).findRealtimeByIds(List.of("RT01", "RT_NEW"));
            verify(opsRepository, never()).findRealtimeItems();
            // 批量通道一次交给仓储（M1 消除逐条 SQL）
            verify(opsRepository).upsertRealtime(List.of(upd, add));
            // 审计：批量 objectId 用短标识，前后快照都写
            verify(auditWriter).write(eq("实时值采集"), eq("realtime"), eq("batch(2)"), anyString(), anyString());
            // 实时值无读缓存，采集不得失效缓存
            verifyNoInteractions(cacheSupport);
        }
    }

    @Nested
    @DisplayName("首页快照刷新")
    class RefreshHomeStat {

        @Test
        @DisplayName("null/总数缺失/负数拒绝 400")
        void totalInvalidRejected() {
            assert400(() -> service.refreshHomeStat(null));
            assert400(() -> service.refreshHomeStat(stat(null, 10)));
            assert400(() -> service.refreshHomeStat(stat(-1, 0)));
        }

        @Test
        @DisplayName("已接入超总数/负数拒绝 400")
        void ingestedInvalidRejected() {
            assert400(() -> service.refreshHomeStat(stat(10, 11)));
            assert400(() -> service.refreshHomeStat(stat(10, -1)));
            assert400(() -> service.refreshHomeStat(stat(10, null)));
        }

        @Test
        @DisplayName("直采/人工/监测负数、监测超总数拒绝 400")
        void countsInvalidRejected() {
            IndHomeSummary s = stat(10, 5);
            s.setDirect(-1);
            assert400(() -> service.refreshHomeStat(s));
            IndHomeSummary m = stat(10, 5);
            m.setMonitored(11);
            assert400(() -> service.refreshHomeStat(m));
        }

        @Test
        @DisplayName("L4：直采＋人工超已接入拒绝 400")
        void directManualOverIngestedRejected() {
            IndHomeSummary s = stat(100, 50);
            s.setDirect(30);
            s.setManual(25);
            ServiceException ex = assert400(() -> service.refreshHomeStat(s));
            assertTrue(ex.getMessage().contains("直采与人工"));
        }

        @Test
        @DisplayName("L4：部门统计负数/空白部门名拒绝 400")
        void deptStatsInvalidRejected() {
            IndHomeSummary s = stat(100, 50);
            IndDeptStat negative = dept("业务指标", 10, 5);
            negative.setWarn(-1);
            s.setDeptStats(List.of(negative));
            assert400(() -> service.refreshHomeStat(s));

            IndHomeSummary blank = stat(100, 50);
            blank.setDeptStats(List.of(dept("", 10, 5)));
            assert400(() -> service.refreshHomeStat(blank));
        }

        @Test
        @DisplayName("L4 种子反证：部门 ingested(247)>monitored(62) 是合法口径，不得误拒")
        void deptIngestedOverMonitoredAccepted() {
            IndHomeSummary s = stat(1872, 1155);
            s.setDeptStats(List.of(dept("业务指标", 247, 62)));
            IndHomeSummary res = service.refreshHomeStat(s);
            assertEquals(61.7, res.getRate(), 1e-9);
            verify(opsRepository).refreshHomeStat(s);
            verify(cacheSupport).evictHomeCache();
        }

        @Test
        @DisplayName("L4：单位出数 ingested>total/direct>ingested/rate>100/空白 unitId 拒绝 400")
        void unitIngestInvalidRejected() {
            IndHomeSummary over = stat(100, 50);
            over.setUnitIngest(List.of(unit("GD", 10, 11)));
            assert400(() -> service.refreshHomeStat(over));

            IndHomeSummary directOver = stat(100, 50);
            IndUnitIngest u = unit("GD", 10, 10);
            u.setDirect(11);
            directOver.setUnitIngest(List.of(u));
            assert400(() -> service.refreshHomeStat(directOver));

            IndHomeSummary rateOver = stat(100, 50);
            IndUnitIngest r = unit("GD", 10, 10);
            r.setRate(100.5);
            rateOver.setUnitIngest(List.of(r));
            assert400(() -> service.refreshHomeStat(rateOver));

            IndHomeSummary blankId = stat(100, 50);
            blankId.setUnitIngest(List.of(unit("", 10, 10)));
            assert400(() -> service.refreshHomeStat(blankId));
        }

        @Test
        @DisplayName("缺省兜底 0＋rate/demoCount 读侧口径＋提交后失效缓存")
        void defaultsAndRateHappyPath() {
            IndHomeSummary s = stat(1872, 1155);
            IndHomeSummary res = service.refreshHomeStat(s);
            assertEquals(0, res.getDirect().intValue());
            assertEquals(0, res.getManual().intValue());
            assertEquals(0, res.getMonitored().intValue());
            assertEquals(61.7, res.getRate(), 1e-9);
            assertEquals(0, res.getDemoCount().intValue());
            // 20261115-chenweihua before 快照可为 null（findHomeStat 未 stub），any(Object.class) 不匹配 null，用 nullable
            verify(auditWriter).write(eq("刷新首页统计"), eq("homeStat"), eq("1"), nullable(Object.class), any(Object.class));
            verify(cacheSupport).evictHomeCache();
        }

        @Test
        @DisplayName("total=0 时 rate=0 不除零")
        void rateZeroWhenTotalZero() {
            IndHomeSummary res = service.refreshHomeStat(stat(0, 0));
            assertEquals(0.0, res.getRate(), 1e-9);
        }

        @Test
        @DisplayName("拒绝路径不落库不失效缓存")
        void rejectedPathHasNoSideEffects() {
            assert400(() -> service.refreshHomeStat(stat(10, 11)));
            verify(opsRepository, never()).refreshHomeStat(any());
            verifyNoInteractions(cacheSupport);
        }
    }
}