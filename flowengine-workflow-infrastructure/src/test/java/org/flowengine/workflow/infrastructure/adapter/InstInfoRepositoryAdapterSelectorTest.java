package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
 * {@link InstInfoRepositoryAdapter#findSelectorPage} 委托契约测试（AD-002 第三批）。
 *
 * <p>钉死：选择器查询走 selectPage（分页），Page 的 current/size 原样下发；
 * Wrapper 条件与迁移前 service 直拼逐字对应——delete_status=0 恒定、procKey/status 等值、
 * keyword 为 name/sn/starter 三字段 OR LIKE、startime 倒序；记录 PO→领域逐字段映射。
 *
 * <p>LambdaQueryWrapper 的列名解析依赖 MyBatis-Plus TableInfo 缓存，
 * 纯单测无 Spring/MyBatis 启动，故 {@code @BeforeAll} 手工初始化 InstInfoPO 的 TableInfo。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter findSelectorPage 委托契约")
@Tag("dev")
class InstInfoRepositoryAdapterSelectorTest {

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
        po.setName("请假申请");
        po.setSn("SN-001");
        po.setStarter("1001");
        po.setStatus(2);
        po.setDeleteStatus(0);
        po.setProcKey("leaveProcess");
        po.setCurrentStepName("部门审批");
        return po;
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("findSelectorPage：分页参数原样下发，条件含 delete_status/procKey/status/keyword 三字段 OR/startime 倒序")
    void findSelectorPage_should_build_expected_wrapper_and_page() {
        Page<InstInfoPO> result = new Page<>(1, 10);
        result.setRecords(List.of(po()));
        when(instInfoMapper.<Page<InstInfoPO>>selectPage(any(), any())).thenReturn(result);

        List<InstInfo> rows = adapter.findSelectorPage("kw", "leaveProcess", 2, 1, 10);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getInstId()).isEqualTo("inst-001");
        assertThat(rows.get(0).getName()).isEqualTo("请假申请");
        assertThat(rows.get(0).getStatus()).isEqualTo(2);
        assertThat(rows.get(0).getCurrentStepName()).isEqualTo("部门审批");

        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).<Page<InstInfoPO>>selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(1);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(10);

        LambdaQueryWrapper<InstInfoPO> wrapper = wrapperCaptor.getValue();
        // getSqlSegment() 先触发 MP 惰性参数物化，paramNameValuePairs 才有值
        String sql = wrapper.getSqlSegment();
        // delete_status=0 恒定 + procKey/status 等值 + keyword 三字段 LIKE（MP 把 like 值包成 %kw%）
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains(0, "leaveProcess", 2, "%kw%");
        assertThat(sql).contains("delete_status");
        assertThat(sql).contains("proc_key");
        assertThat(sql).contains("status");
        assertThat(sql).contains("name");
        assertThat(sql).contains("sn");
        assertThat(sql).contains("starter");
        assertThat(sql).contains("OR");
        assertThat(sql).contains("start_time");
        assertThat(sql).contains("ORDER BY");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("findSelectorPage：keyword/procKey/status 为 null/空白时不追加对应条件，仅保留 delete_status=0")
    void findSelectorPage_should_skip_optional_conditions_when_blank() {
        Page<InstInfoPO> result = new Page<>(1, 10);
        result.setRecords(List.of());
        when(instInfoMapper.<Page<InstInfoPO>>selectPage(any(), any())).thenReturn(result);

        List<InstInfo> rows = adapter.findSelectorPage("  ", null, null, 1, 10);

        assertThat(rows).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).<Page<InstInfoPO>>selectPage(any(), wrapperCaptor.capture());
        LambdaQueryWrapper<InstInfoPO> wrapper = wrapperCaptor.getValue();
        String sql = wrapper.getSqlSegment();
        // 只有 delete_status=0 一个等值参数；无 LIKE、无 proc_key/status 条件
        assertThat(wrapper.getParamNameValuePairs().values()).containsExactly(0);
        assertThat(sql).doesNotContain("LIKE");
        assertThat(sql).doesNotContain("proc_key");
    }
}