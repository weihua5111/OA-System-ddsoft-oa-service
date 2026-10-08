package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.repository.impl.FeRsvOrderRepositoryImpl;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderResourceMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderSlotMapper;
import org.flowengine.reservation.infrastructure.mapper.RsvDeptStatMapper;
import org.flowengine.reservation.infrastructure.support.OrderDataScopeSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 单号种子计数的查询条件回归测试。
 * 20261007-chenweihua：复现联调发现的订单提交 500——软删订单的单号仍占用
 * uk_rsv_order_no 唯一索引，但种子计数把 del_flag 过滤掉了，
 * 导致重启/清库后生成的单号与软删行撞车且重试号一并撞车。
 * 种子计数的用途是「跳过当日已被占用过的号段」，因此必须统计含软删在内的全部订单行。
 */
@Tag("dev")
class OrderNoSeedCountTest {

    private FeRsvOrderMapper orderMapper;
    private FeRsvOrderRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        // 单测没有 MyBatis 运行时，手动注册实体的列缓存，让 LambdaQueryWrapper 能解析方法引用
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FeRsvOrder.class);
    }

    @BeforeEach
    void setUp() {
        orderMapper = mock(FeRsvOrderMapper.class);
        repository = new FeRsvOrderRepositoryImpl(orderMapper,
            mock(FeRsvOrderSlotMapper.class), mock(FeRsvOrderResourceMapper.class),
            mock(OrderDataScopeSupport.class), mock(RsvDeptStatMapper.class));
    }

    @Test
    void seedCountMustIncludeSoftDeletedRows() {
        when(orderMapper.selectCount(any())).thenReturn(3L);

        repository.countCreatedSince(LocalDateTime.of(2026, 10, 7, 0, 0));

        ArgumentCaptor<LambdaQueryWrapper<FeRsvOrder>> captor =
            ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(orderMapper).selectCount(captor.capture());
        String segment = captor.getValue().getSqlSegment();
        // 种子计数不做 del_flag 过滤：软删行占用的单号同样是「已消耗」的号段
        assertFalse(segment.contains("del_flag"),
            "种子计数不应过滤 del_flag，否则软删行占用的单号会被重新生成导致唯一索引冲突");
        assertTrue(segment.contains("create_time"), "种子计数仍须限定当日时间范围");
    }
}
