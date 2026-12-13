package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.domain.model.instance.InstInfo;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InstInfoRepositoryAdapter#findMyRelatePage} 委托契约测试（AD-002 第十三批）。
 *
 * <p>第十三批把 ProcessInstanceManagementService.getMyRelateInstList 直拼的
 * {@code LambdaQueryWrapper<InstInfoPO>} 收敛进适配器。本测试逐字钉死迁移前口径：
 * 同人重复双 {@code starter = ?} OR 条件（历史写法刻意保留不去重）、
 * {@code delete_status = 0} 恒定、keyword 为 name/sn 两字段 OR（与选择器三字段口径刻意不同）、
 * startime 倒序、Page(current,size) 原样下发、records 逐字段转领域模型。
 *
 * <p>LambdaQueryWrapper 的列名解析依赖 MyBatis-Plus TableInfo 缓存，
 * 纯单测无 Spring/MyBatis 启动，故 {@code @BeforeAll} 手工初始化 InstInfoPO 的 TableInfo。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter findMyRelatePage 委托契约")
@Tag("dev")
class InstInfoRepositoryAdapterBatch13Test {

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

    private static InstInfoPO po() {
        InstInfoPO po = new InstInfoPO();
        po.setInstId("inst-001");
        po.setName("出差申请");
        po.setSn("SN-9");
        po.setStarter("1001");
        po.setStatus(1);
        po.setDeleteStatus(0);
        return po;
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("findMyRelatePage：双 starter 重复条件与 delete_status=0 恒定，startime 倒序，Page 原样下发")
    void findMyRelatePage_should_build_expected_wrapper_and_page() {
        Page<InstInfoPO> result = new Page<>(2, 20);
        result.setRecords(List.of(po()));
        when(instInfoMapper.<Page<InstInfoPO>>selectPage(any(), any())).thenReturn(result);

        List<InstInfo> rows = adapter.findMyRelatePage("1001", "kw", 2, 20);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getInstId()).isEqualTo("inst-001");
        assertThat(rows.get(0).getStarter()).isEqualTo("1001");

        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).<Page<InstInfoPO>>selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(20);

        LambdaQueryWrapper<InstInfoPO> wrapper = wrapperCaptor.getValue();
        String sql = wrapper.getSqlSegment();
        // 同人重复双条件历史写法：starter 出现两次 OR 分支 + 两个 1001 参数值
        assertThat(wrapper.getParamNameValuePairs().values())
                .containsExactlyInAnyOrder("1001", "1001", 0, "%kw%", "%kw%");
        assertThat(sql).contains("starter");
        assertThat(sql).contains("OR starter");
        assertThat(sql).contains("delete_status");
        assertThat(sql).contains("name");
        assertThat(sql).contains("sn");
        assertThat(sql).doesNotContain("starter LIKE");
        assertThat(sql).contains("start_time");
        assertThat(sql).contains("ORDER BY");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("findMyRelatePage：keyword 空白不追加 LIKE 分组，仅保留双 starter 与 delete_status")
    void findMyRelatePage_should_skip_keyword_condition_when_blank() {
        Page<InstInfoPO> result = new Page<>(1, 10);
        result.setRecords(List.of());
        when(instInfoMapper.<Page<InstInfoPO>>selectPage(any(), any())).thenReturn(result);

        List<InstInfo> rows = adapter.findMyRelatePage("1001", "  ", 1, 10);

        assertThat(rows).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).<Page<InstInfoPO>>selectPage(any(), wrapperCaptor.capture());
        LambdaQueryWrapper<InstInfoPO> wrapper = wrapperCaptor.getValue();
        // 先物化 SQL 段（MP 嵌套 and() 的参数是延迟并入 paramNameValuePairs 的），再断言参数集
        assertThat(wrapper.getSqlSegment()).doesNotContain("LIKE");
        assertThat(wrapper.getParamNameValuePairs().values()).containsExactlyInAnyOrder("1001", "1001", 0);
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("deleteByInstId：Wrapper 仅 inst_id 等值，逐字等价迁移前 application 层 MP delete，行数原样透传")
    void deleteByInstId_should_reproduce_original_mp_delete() {
        when(instInfoMapper.delete(any())).thenReturn(2);

        int deleted = adapter.deleteByInstId("inst-9");

        assertThat(deleted).isEqualTo(2);
        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).delete(wrapperCaptor.capture());
        LambdaQueryWrapper<InstInfoPO> wrapper = wrapperCaptor.getValue();
        assertThat(wrapper.getTargetSql()).isEqualTo("(inst_id = ?)");
        assertThat(wrapper.getParamNameValuePairs().values()).containsExactly("inst-9");
    }
}
