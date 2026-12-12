package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.Model;
import org.flowengine.workflow.infrastructure.workflow.mapper.ModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ModelPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ModelRepositoryAdapter} 第九批委托契约测试。
 *
 * <p>钉死薄委托（五个方法不调错 Mapper 方法）、PO↔领域全 18 字段逐字等价
 * （字段集差分 + 全字段值往返）、兼容别名与 PO 同语义、null 语义。
 * FlowableModelEditorService 的整行读改写依赖全字段写回口径与旧 PO 直连一致。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ModelRepositoryAdapter 委托契约（第九批）")
@Tag("dev")
class ModelRepositoryAdapterBatch9Test {

    @Mock
    private ModelMapper modelMapper;

    @InjectMocks
    private ModelRepositoryAdapter adapter;

    private static ModelPO fullPo() {
        ModelPO po = new ModelPO();
        po.setId(5L);
        po.setModelKey("finance");
        po.setName("财务报销");
        po.setVersion(3);
        po.setCategoryId(7L);
        po.setDescription("描述");
        po.setAutoBeginNumber(1);
        po.setAutoNumberLength(6);
        po.setWorkNameExpression("expr");
        po.setMaxNumber(999);
        po.setCreator("sys_user:7");
        po.setCreatime(LocalDateTime.of(2026, 1, 1, 0, 0));
        po.setModelEditorJson("{\"a\":1}");
        po.setBpmnXml("<xml/>");
        po.setSvgXml("<svg/>");
        po.setFormJson("{}");
        po.setStatus("published");
        po.setDelFlag(0);
        return po;
    }

    private static void assertAllFields(Model d, ModelPO po) {
        assertThat(d.getId()).isEqualTo(po.getId());
        assertThat(d.getModelKey()).isEqualTo(po.getModelKey());
        assertThat(d.getName()).isEqualTo(po.getName());
        assertThat(d.getVersion()).isEqualTo(po.getVersion());
        assertThat(d.getCategoryId()).isEqualTo(po.getCategoryId());
        assertThat(d.getDescription()).isEqualTo(po.getDescription());
        assertThat(d.getAutoBeginNumber()).isEqualTo(po.getAutoBeginNumber());
        assertThat(d.getAutoNumberLength()).isEqualTo(po.getAutoNumberLength());
        assertThat(d.getWorkNameExpression()).isEqualTo(po.getWorkNameExpression());
        assertThat(d.getMaxNumber()).isEqualTo(po.getMaxNumber());
        assertThat(d.getCreator()).isEqualTo(po.getCreator());
        assertThat(d.getCreatime()).isEqualTo(po.getCreatime());
        assertThat(d.getModelEditorJson()).isEqualTo(po.getModelEditorJson());
        assertThat(d.getBpmnXml()).isEqualTo(po.getBpmnXml());
        assertThat(d.getSvgXml()).isEqualTo(po.getSvgXml());
        assertThat(d.getFormJson()).isEqualTo(po.getFormJson());
        assertThat(d.getStatus()).isEqualTo(po.getStatus());
        assertThat(d.getDelFlag()).isEqualTo(po.getDelFlag());
    }

    private static Set<String> instanceFieldNames(Class<?> clazz) {
        return Arrays.stream(clazz.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .map(Field::getName)
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("领域模型与 PO 实例字段集差分为零（18 字段平移）")
    void 字段集差分为零() {
        assertThat(instanceFieldNames(Model.class))
                .isEqualTo(instanceFieldNames(ModelPO.class));
    }

    @Test
    @DisplayName("兼容别名与 PO 同语义：getKey=modelKey、getCateid=categoryId、setKey 写 modelKey")
    void 兼容别名等价() {
        Model d = new Model();
        d.setKey("finance");
        d.setCategoryId(7L);
        assertThat(d.getKey()).isEqualTo(d.getModelKey());
        assertThat(d.getCateid()).isEqualTo(d.getCategoryId());

        ModelPO po = new ModelPO();
        po.setKey("finance");
        po.setCateid(7L);
        assertThat(po.getKey()).isEqualTo(d.getKey());
        assertThat(po.getCateid()).isEqualTo(d.getCateid());
    }

    @Test
    @DisplayName("selectByModelId：String 入参原样转交 Object 重载，PO→领域全 18 字段")
    void selectByModelId薄委托与全字段映射() {
        ModelPO po = fullPo();
        when(modelMapper.selectByModelId("5")).thenReturn(po);

        Model d = adapter.selectByModelId("5");

        assertAllFields(d, po);
        verify(modelMapper).selectByModelId("5");
        verifyNoMoreInteractions(modelMapper);
    }

    @Test
    @DisplayName("selectByModelId：未命中返回 null")
    void selectByModelId_null语义() {
        when(modelMapper.selectByModelId("none")).thenReturn(null);
        assertThat(adapter.selectByModelId("none")).isNull();
    }

    @Test
    @DisplayName("updateById：领域→PO 全 18 字段写回（读改写不丢列），影响行数透传")
    void updateById全字段写回() {
        ModelPO source = fullPo();
        when(modelMapper.selectByModelId("5")).thenReturn(source);
        Model d = adapter.selectByModelId("5");
        d.setModelEditorJson("{\"b\":2}");
        when(modelMapper.updateById(org.mockito.ArgumentMatchers.any(ModelPO.class))).thenReturn(1);

        assertThat(adapter.updateById(d)).isEqualTo(1);

        ArgumentCaptor<ModelPO> cap = ArgumentCaptor.forClass(ModelPO.class);
        verify(modelMapper).updateById(cap.capture());
        ModelPO written = cap.getValue();
        assertThat(written.getModelEditorJson()).isEqualTo("{\"b\":2}");
        // 其余 17 字段原值回写（与旧 PO 直连的整行读改写一致）
        assertThat(written.getId()).isEqualTo(source.getId());
        assertThat(written.getModelKey()).isEqualTo(source.getModelKey());
        assertThat(written.getName()).isEqualTo(source.getName());
        assertThat(written.getVersion()).isEqualTo(source.getVersion());
        assertThat(written.getCategoryId()).isEqualTo(source.getCategoryId());
        assertThat(written.getDescription()).isEqualTo(source.getDescription());
        assertThat(written.getAutoBeginNumber()).isEqualTo(source.getAutoBeginNumber());
        assertThat(written.getAutoNumberLength()).isEqualTo(source.getAutoNumberLength());
        assertThat(written.getWorkNameExpression()).isEqualTo(source.getWorkNameExpression());
        assertThat(written.getMaxNumber()).isEqualTo(source.getMaxNumber());
        assertThat(written.getCreator()).isEqualTo(source.getCreator());
        assertThat(written.getCreatime()).isEqualTo(source.getCreatime());
        assertThat(written.getBpmnXml()).isEqualTo(source.getBpmnXml());
        assertThat(written.getSvgXml()).isEqualTo(source.getSvgXml());
        assertThat(written.getFormJson()).isEqualTo(source.getFormJson());
        assertThat(written.getStatus()).isEqualTo(source.getStatus());
        assertThat(written.getDelFlag()).isEqualTo(source.getDelFlag());
    }

    @Test
    @DisplayName("三个单列查询：原样转交，返回值不做加工")
    void 单列查询薄委托() {
        when(modelMapper.selectModelKeyById(9L)).thenReturn("mk");
        assertThat(adapter.selectModelKeyById(9L)).isEqualTo("mk");
        verify(modelMapper).selectModelKeyById(9L);

        when(modelMapper.selectPreferredIdByModelKey("mk")).thenReturn(9L);
        assertThat(adapter.selectPreferredIdByModelKey("mk")).isEqualTo(9L);
        verify(modelMapper).selectPreferredIdByModelKey("mk");

        when(modelMapper.selectExternalUseByModelRef("9")).thenReturn(1);
        assertThat(adapter.selectExternalUseByModelRef("9")).isEqualTo(1);
        verify(modelMapper).selectExternalUseByModelRef("9");

        when(modelMapper.selectExternalUseByModelRef("none")).thenReturn(null);
        assertThat(adapter.selectExternalUseByModelRef("none")).isNull();
    }
}