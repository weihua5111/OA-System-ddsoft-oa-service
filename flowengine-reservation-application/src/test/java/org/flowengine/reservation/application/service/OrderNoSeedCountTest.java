package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.reservation.infrastructure.repository.impl.FeRsvOrderRepositoryImpl;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderResourceMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderSlotMapper;
import org.flowengine.reservation.infrastructure.mapper.RsvDeptStatMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderPO;
import org.flowengine.reservation.infrastructure.support.OrderDataScopeSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 单号种子查询条件回归测试。
 * 20261007-chenweihua：复现联调发现的订单提交 500——软删订单的单号仍占用
 * uk_rsv_order_no 唯一索引，但种子查询把 del_flag 过滤掉了，
 * 导致重启/清库后生成的单号与软删行撞车且重试号一并撞车。
 * 种子查询的用途是「跳过当日已被占用过的号段」，因此必须统计含软删在内的全部订单行。
 *
 * <p>20261009-audit：种子来源由「当日条数」（{@code countCreatedSince}）改为
 * 「当日已消费的最大序号」（{@code maxSeqCreatedSince}）——条数在序号有空洞时
 * 会低于最大序号，新号仍会撞已存在的真实单号。故本类补上对 maxSeq 路径的覆盖：
 * ① 取的是单号尾 6 位序号的最大值；② 同样不过滤 del_flag；③ 空结果返回 0 而不抛空指针。
 */
@Tag("dev")
@DisplayName("单号种子查询条件")
class OrderNoSeedCountTest {

    private FeRsvOrderMapper orderMapper;
    private FeRsvOrderRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        // 单测没有 MyBatis 运行时，手动注册持久化对象的列缓存，让 LambdaQueryWrapper 能解析方法引用
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FeRsvOrderPO.class);
    }

    @BeforeEach
    void setUp() {
        orderMapper = mock(FeRsvOrderMapper.class);
        repository = new FeRsvOrderRepositoryImpl(orderMapper,
            mock(FeRsvOrderSlotMapper.class), mock(FeRsvOrderResourceMapper.class),
            mock(OrderDataScopeSupport.class), mock(RsvDeptStatMapper.class));
    }

    @Test
    @DisplayName("条数种子不过滤 del_flag")
    void seedCountMustIncludeSoftDeletedRows() {
        when(orderMapper.selectCount(any())).thenReturn(3L);

        repository.countCreatedSince(LocalDateTime.of(2026, 10, 7, 0, 0));

        ArgumentCaptor<LambdaQueryWrapper<FeRsvOrderPO>> captor =
            ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(orderMapper).selectCount(captor.capture());
        String segment = captor.getValue().getSqlSegment();
        // 种子查询不做 del_flag 过滤：软删行占用的单号同样是「已消耗」的号段
        assertFalse(segment.contains("del_flag"),
            "种子查询不应过滤 del_flag，否则软删行占用的单号会被重新生成导致唯一索引冲突");
        assertTrue(segment.contains("create_time"), "种子查询仍须限定当日时间范围");
    }

    @Test
    @DisplayName("最大序号种子取单号尾 6 位最大值，且不过滤 del_flag")
    void seedTakesMaxSeqIncludingSoftDeleted() {
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> row = new HashMap<>();
        row.put("max_seq", 7);
        rows.add(row);
        when(orderMapper.selectMaps(any())).thenReturn(rows);

        long max = repository.maxSeqCreatedSince(LocalDateTime.of(2026, 10, 9, 0, 0));

        assertEquals(7L, max, "应返回聚合列 max_seq 的值");
        ArgumentCaptor<QueryWrapper<FeRsvOrderPO>> captor =
            ArgumentCaptor.forClass(QueryWrapper.class);
        verify(orderMapper).selectMaps(captor.capture());
        String select = captor.getValue().getSqlSelect();
        assertTrue(select.contains("RIGHT(order_no, 6)"),
            "种子须取单号尾 6 位序号的当日最大值，实际 select：" + select);
        assertFalse(captor.getValue().getSqlSegment().contains("del_flag"),
            "种子不应过滤 del_flag，否则软删行占用的序号会被重新生成导致唯一索引冲突");
    }

    @Test
    @DisplayName("当日无单时最大序号种子为 0，不抛空指针")
    void seedMaxSeqIsZeroWhenNoRows() {
        when(orderMapper.selectMaps(any())).thenReturn(new ArrayList<>());
        assertEquals(0L, repository.maxSeqCreatedSince(LocalDateTime.of(2026, 10, 9, 0, 0)),
            "空结果应返回 0");

        when(orderMapper.selectMaps(any())).thenReturn(null);
        assertEquals(0L, repository.maxSeqCreatedSince(LocalDateTime.of(2026, 10, 9, 0, 0)),
            "null 结果应返回 0 而不是抛空指针");
    }
}
