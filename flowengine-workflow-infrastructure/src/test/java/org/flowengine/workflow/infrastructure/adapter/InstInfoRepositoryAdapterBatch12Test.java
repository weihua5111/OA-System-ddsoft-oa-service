package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InstInfoRepositoryAdapter} 第十二批新增方法委托契约测试。
 *
 * <p>钉死五条薄委托：findFirstByProcKey 原样走 selectByProcKey 自定义 SQL
 * （多条 TooManyResults 语义随 Mapper 透传，空白入参不短路——与直连口径一致）；
 * findByStarterAndStatus 走 XML SQL、null 回退空列表并逐行 toDomain；
 * countByStarter / countByStarterAndStatus / countGroupByProcId 返回值零加工，
 * 行 Map 键名 procId/count 原样透出。同表不同口径端口（findByProcKey 的 MP Wrapper 版）
 * 与本批 findFirstByProcKey 分立，本测试同时锁定互不串用。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter 第十二批新增委托契约")
@Tag("dev")
class InstInfoRepositoryAdapterBatch12Test {

    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstInfoRepositoryAdapter adapter;

    @Test
    @DisplayName("findFirstByProcKey 委托 selectByProcKey，null→Optional.empty、命中→Optional.of")
    void 单条procKey查询委托() {
        InstInfoPO po = new InstInfoPO();
        po.setInstId("i-1");
        po.setProcKey("leave");
        when(instInfoMapper.selectByProcKey("leave")).thenReturn(po);

        Optional<InstInfo> got = adapter.findFirstByProcKey("leave");

        assertThat(got).isPresent();
        assertThat(got.get().getInstId()).isEqualTo("i-1");
        assertThat(got.get().getProcKey()).isEqualTo("leave");

        when(instInfoMapper.selectByProcKey("none")).thenReturn(null);
        assertThat(adapter.findFirstByProcKey("none")).isEmpty();
        verify(instInfoMapper).selectByProcKey(eq("none"));
    }

    @Test
    @DisplayName("findByStarterAndStatus 委托 XML SQL，null 回退空列表")
    void 发起人状态分页委托() {
        when(instInfoMapper.selectByStarterAndStatus("1001", 2, 0, 10)).thenReturn(null);
        assertThat(adapter.findByStarterAndStatus("1001", 2, 0, 10)).isEmpty();

        InstInfoPO po = new InstInfoPO();
        po.setInstId("i-9");
        po.setStarter("1001");
        po.setStatus(2);
        when(instInfoMapper.selectByStarterAndStatus("1001", 3, 10, 10))
                .thenReturn(java.util.Arrays.asList(po, null));

        List<InstInfo> got = adapter.findByStarterAndStatus("1001", 3, 10, 10);

        assertThat(got).hasSize(2);
        assertThat(got.get(0).getInstId()).isEqualTo("i-9");
        assertThat(got.get(1)).isNull();
    }

    @Test
    @DisplayName("countByStarter/countByStarterAndStatus 返回值零加工")
    void 计数原样透传() {
        when(instInfoMapper.countByStarter("1001")).thenReturn(7L);
        assertThat(adapter.countByStarter("1001")).isEqualTo(7L);
        when(instInfoMapper.countByStarterAndStatus("1001", 4)).thenReturn(0L);
        assertThat(adapter.countByStarterAndStatus("1001", 4)).isEqualTo(0L);
    }

    @Test
    @DisplayName("countGroupByProcId 行 Map 键名 procId/count 原样，null 回退空列表")
    void 分组计数键名原样() {
        Map<String, Object> r = Map.of("procId", "leave", "count", 6L);
        when(instInfoMapper.countGroupByProcId()).thenReturn(List.of(r));
        List<Map<String, Object>> rows = adapter.countGroupByProcId();
        assertThat(rows).containsExactly(r);
        assertThat(rows.get(0)).containsOnlyKeys("procId", "count");

        when(instInfoMapper.countGroupByProcId()).thenReturn(null);
        assertThat(adapter.countGroupByProcId()).isEmpty();
    }
}
