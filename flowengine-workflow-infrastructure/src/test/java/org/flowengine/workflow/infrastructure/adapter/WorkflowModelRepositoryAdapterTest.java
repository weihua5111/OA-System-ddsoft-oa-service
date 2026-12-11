package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link WorkflowModelRepositoryAdapter} 委托契约测试（AD-002 第四批，
 * BpmnStepNameResolver 注入端口化）。
 *
 * <p>钉死：findById 走 BaseMapper.selectById（与迁移前调用点同一方法，删除可见性
 * 由 MP 逻辑删除配置决定，适配器不自加条件）；findFirstByModelKey 的 Wrapper
 * 与迁移前 service 直拼逐字对应——eq(model_key) + last("LIMIT 1")、<b>无 ORDER BY</b>，
 * 与 findByModelKey（按版本倒序取最新）刻意不同口径；取首行，null/空列表返回 empty；
 * bpmnXml/modelStepJson 两个解析源字段映射不丢。
 *
 * <p>LambdaQueryWrapper 的列名解析依赖 MyBatis-Plus TableInfo 缓存，
 * 纯单测无 Spring/MyBatis 启动，故 {@code @BeforeAll} 手工初始化 WorkflowModelPO 的 TableInfo。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowModelRepositoryAdapter 委托契约（第四批）")
@Tag("dev")
class WorkflowModelRepositoryAdapterTest {

    @Mock
    private WorkflowModelMapper workflowModelMapper;

    @InjectMocks
    private WorkflowModelRepositoryAdapter adapter;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(WorkflowModelPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, WorkflowModelPO.class);
    }

    private static WorkflowModelPO po() {
        WorkflowModelPO po = new WorkflowModelPO();
        po.setId(123L);
        po.setModelKey("model_7fcc0acc336e4fbd");
        po.setBpmnXml("<bpmn:userTask id=\"Activity_1\" name=\"申请填单\"/>");
        po.setModelStepJson("[{\"stepId\":\"StartEvent_1\",\"stepName\":\"开始事件\"}]");
        return po;
    }

    @Test
    @DisplayName("findById：委托 selectById，bpmnXml/modelStepJson 映射不丢；未命中返回 empty")
    void findById_should_delegate_selectById_and_map_parse_sources() {
        when(workflowModelMapper.selectById(123L)).thenReturn(po());

        Optional<WorkflowModel> model = adapter.findById(123L);

        assertThat(model).isPresent();
        assertThat(model.get().getId()).isEqualTo(123L);
        assertThat(model.get().getModelKey()).isEqualTo("model_7fcc0acc336e4fbd");
        assertThat(model.get().getBpmnXml()).isEqualTo("<bpmn:userTask id=\"Activity_1\" name=\"申请填单\"/>");
        assertThat(model.get().getModelStepJson()).isEqualTo("[{\"stepId\":\"StartEvent_1\",\"stepName\":\"开始事件\"}]");
        verify(workflowModelMapper).selectById(123L);
        verifyNoMoreInteractions(workflowModelMapper);

        when(workflowModelMapper.selectById(404L)).thenReturn(null);
        assertThat(adapter.findById(404L)).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("findFirstByModelKey：eq(model_key)+LIMIT 1、无 ORDER BY，取首行并映射解析源字段")
    void findFirstByModelKey_should_build_expected_wrapper_and_take_first() {
        WorkflowModelPO second = new WorkflowModelPO();
        second.setId(456L);
        when(workflowModelMapper.selectList(any())).thenReturn(List.of(po(), second));

        Optional<WorkflowModel> model = adapter.findFirstByModelKey("model_7fcc0acc336e4fbd");

        assertThat(model).isPresent();
        assertThat(model.get().getId()).isEqualTo(123L);
        assertThat(model.get().getBpmnXml()).isEqualTo("<bpmn:userTask id=\"Activity_1\" name=\"申请填单\"/>");
        assertThat(model.get().getModelStepJson()).isEqualTo("[{\"stepId\":\"StartEvent_1\",\"stepName\":\"开始事件\"}]");

        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(workflowModelMapper).selectList(wrapperCaptor.capture());
        LambdaQueryWrapper<WorkflowModelPO> wrapper = wrapperCaptor.getValue();
        // getSqlSegment() 先触发 MP 惰性参数物化，paramNameValuePairs 才有值
        String sql = wrapper.getSqlSegment();
        assertThat(wrapper.getParamNameValuePairs().values()).containsExactly("model_7fcc0acc336e4fbd");
        assertThat(sql).contains("model_key");
        assertThat(sql).contains("LIMIT 1");
        // 与 findByModelKey（版本倒序取最新）刻意不同：本方法不排序
        assertThat(sql).doesNotContain("ORDER BY");
        verifyNoMoreInteractions(workflowModelMapper);
    }

    @Test
    @DisplayName("findFirstByModelKey：null/空列表返回 empty；Mapper 异常原样上抛")
    void findFirstByModelKey_should_handle_empty_and_propagate_exception() {
        when(workflowModelMapper.selectList(any())).thenReturn(null);
        assertThat(adapter.findFirstByModelKey("model_x")).isEmpty();

        when(workflowModelMapper.selectList(any())).thenReturn(List.of());
        assertThat(adapter.findFirstByModelKey("model_x")).isEmpty();

        RuntimeException boom = new RuntimeException("db down");
        when(workflowModelMapper.selectList(any())).thenThrow(boom);
        assertThatThrownBy(() -> adapter.findFirstByModelKey("model_x")).isSameAs(boom);
    }
}