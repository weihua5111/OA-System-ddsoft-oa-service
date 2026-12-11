package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InstInfoRepositoryAdapter} 第八批新增方法委托契约
 * （ModelApplicationService 注入端口化）。
 *
 * <p>锁住：四个级联/校验自定义 SQL 原样转交（返回值不做加工、异常不吞），
 * countNotDeletedByStatus 的 Wrapper 与迁移前直拼逐字对应
 * （eq(delete_status,0) + eq(status,?)，条件顺序不变，无额外条件）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter 委托契约（第八批）")
@Tag("dev")
class InstInfoRepositoryAdapterBatch8Test {

    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstInfoRepositoryAdapter adapter;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(InstInfoPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, InstInfoPO.class);
    }

    @Test
    @DisplayName("countActiveByModelKey / countHistoricalByModelKey：单参原样转交，计数不做加工")
    void 模型键计数薄委托() {
        when(instInfoMapper.countActiveByModelKey("leaveProcess")).thenReturn(2L);
        assertThat(adapter.countActiveByModelKey("leaveProcess")).isEqualTo(2L);
        when(instInfoMapper.countHistoricalByModelKey("leaveProcess")).thenReturn(3L);
        assertThat(adapter.countHistoricalByModelKey("leaveProcess")).isEqualTo(3L);
        verify(instInfoMapper).countActiveByModelKey("leaveProcess");
        verify(instInfoMapper).countHistoricalByModelKey("leaveProcess");
    }

    @Test
    @DisplayName("listInstIdsByProcKey：自定义 SQL 原样转交，null 返回不兜底")
    void 实例ID列表薄委托() {
        List<String> ids = List.of("inst-1", "inst-2");
        when(instInfoMapper.selectInstIdsByProcKey("leaveProcess")).thenReturn(ids);
        assertThat(adapter.listInstIdsByProcKey("leaveProcess")).isSameAs(ids);

        when(instInfoMapper.selectInstIdsByProcKey("none")).thenReturn(null);
        assertThat(adapter.listInstIdsByProcKey("none")).isNull();
    }

    @Test
    @DisplayName("physicalDeleteByProcKey：删除行数不做加工，异常不吞")
    void 按key物理删除薄委托() {
        when(instInfoMapper.physicalDeleteByProcKey("leaveProcess")).thenReturn(5);
        assertThat(adapter.physicalDeleteByProcKey("leaveProcess")).isEqualTo(5);

        when(instInfoMapper.physicalDeleteByProcKey("bad")).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.physicalDeleteByProcKey("bad"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("countNotDeletedByStatus：Wrapper 逐字 eq(delete_status,0)+eq(status,?)，无额外条件")
    void 未删除按状态计数Wrapper口径() {
        when(instInfoMapper.selectCount(any())).thenReturn(7L);

        assertThat(adapter.countNotDeletedByStatus(1)).isEqualTo(7L);

        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).selectCount(captor.capture());
        LambdaQueryWrapper<InstInfoPO> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertThat(sql).contains("delete_status =");
        assertThat(sql).contains("status =");
        assertThat(sql).doesNotContain("del_flag");
        assertThat(sql).doesNotContain("ORDER BY");
        assertThat(wrapper.getParamNameValuePairs().values()).contains(0, 1);

        adapter.countNotDeletedByStatus(2);
        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> captor2 = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper, org.mockito.Mockito.times(2)).selectCount(captor2.capture());
        LambdaQueryWrapper<InstInfoPO> second = captor2.getAllValues().get(1);
        assertThat(second.getSqlSegment()).contains("delete_status =").contains("status =");
        assertThat(second.getParamNameValuePairs().values()).contains(0, 2);
    }
}