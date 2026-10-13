package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InstInfoRepositoryAdapter#findByInstIds(List)} 的行为规约测试。
 * <p>
 * <b>为什么必须有这一层测试</b>：application 层测试把端口 mock 掉了，过不到实现。
 * 而"过滤条件零变化"这条硬约束的真正载体是 Mapper 上
 * {@code InstInfoMapper#selectByInstIds} 里的注解 SQL
 * （{@code AND (del_flag = 0 OR del_flag IS NULL)}，IN 走 {@code #{id}} 预编译）。
 * 因此本类钉住一条契约：适配器必须<b>原样委托</b>给 {@code selectByInstIds}，
 * 不得改用 {@code selectList + lambdaQuery} 之类自行拼条件——那正是"顺手优化掉
 * {@code OR del_flag IS NULL}"的入口，改了就会把 del_flag IS NULL 的历史脏数据静默过滤掉。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("InstInfoRepositoryAdapter 批量查询委托契约")
@Tag("dev")
class InstInfoRepositoryAdapterBatchTest {

    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstInfoRepositoryAdapter adapter;

    @Test
    @DisplayName("原样委托 selectByInstIds，不自行拼 WHERE 条件")
    void shouldDelegateToSelectByInstIdsWithSameList() {
        List<String> instIds = List.of("inst-1", "inst-2");
        when(instInfoMapper.selectByInstIds(anyList())).thenReturn(List.of(po(1L, "inst-1")));

        List<InstInfo> result = adapter.findByInstIds(instIds);

        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(instInfoMapper).selectByInstIds(captor.capture());
        // 入参逐字透传：不排序、不去重、不裁剪
        assertThat(captor.getValue()).isSameAs(instIds);
        // 关键断言：没有改走 selectList（即没有自行重建过滤条件）
        verify(instInfoMapper, never()).selectList(org.mockito.ArgumentMatchers.any());
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("PO 转领域模型后 instId 等字段完整保留")
    void shouldMapPoToDomainModel() {
        when(instInfoMapper.selectByInstIds(anyList())).thenReturn(List.of(
                po(7L, "inst-7"),
                po(8L, "inst-8")));

        List<InstInfo> result = adapter.findByInstIds(List.of("inst-7", "inst-8"));

        assertThat(result).extracting(InstInfo::getInstId)
                .containsExactly("inst-7", "inst-8");
        assertThat(result).extracting(InstInfo::getId)
                .containsExactly(7L, 8L);
    }

    @Test
    @DisplayName("del_flag 为 NULL 的行必须保留 —— 对应 SQL 里的 OR del_flag IS NULL")
    void shouldKeepRowsWithNullDelFlag() {
        InstInfoPO nullDelFlag = po(9L, "inst-9");
        nullDelFlag.setDelFlag(null);
        when(instInfoMapper.selectByInstIds(anyList())).thenReturn(List.of(
                po(7L, "inst-7"),
                nullDelFlag));

        List<InstInfo> result = adapter.findByInstIds(List.of("inst-7", "inst-9"));

        // 适配器不得二次过滤 del_flag：删除可见性只由 Mapper 侧 SQL 决定
        assertThat(result).extracting(InstInfo::getInstId)
                .containsExactly("inst-7", "inst-9");
    }

    @Test
    @DisplayName("入参为空/null 时不下发 SQL，返回空列表")
    void shouldSkipQueryWhenIdsBlank() {
        assertThat(adapter.findByInstIds(List.of())).isEmpty();
        assertThat(adapter.findByInstIds(null)).isEmpty();

        verify(instInfoMapper, never()).selectByInstIds(anyList());
    }

    @Test
    @DisplayName("Mapper 返回 null 时按空结果处理，不抛 NPE")
    void shouldTolerateNullMapperResult() {
        when(instInfoMapper.selectByInstIds(anyList())).thenReturn(null);

        assertThat(adapter.findByInstIds(List.of("inst-1"))).isEmpty();
    }

    private static InstInfoPO po(Long id, String instId) {
        InstInfoPO po = new InstInfoPO();
        po.setId(id);
        po.setInstId(instId);
        po.setDelFlag(0);
        return po;
    }
}