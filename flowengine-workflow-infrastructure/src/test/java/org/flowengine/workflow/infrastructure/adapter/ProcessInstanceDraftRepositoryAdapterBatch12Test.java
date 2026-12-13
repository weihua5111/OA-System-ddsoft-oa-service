package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceDraft;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessInstanceDraftMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessInstanceDraftPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessInstanceDraftRepositoryAdapter} 第十二批新增端口契约测试。
 *
 * <p>钉死三条口径：领域模型与 PO 十一字段集差分=0（含 createBy/createTime/updateBy/updateTime，
 * definition_key→processDefinitionKey 为既有命名映射）；查询必须整体套
 * {@code TenantHelper.ignore}（草稿表由表单模块原生 JDBC 落 tenant_id='0'，
 * 跳租户口径与写侧对齐，一旦丢跳租 SQL 就随登录租户过滤而恒空）；
 * business_key 等值 Wrapper 与 null 回退空列表逐字保留。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcessInstanceDraftRepositoryAdapter 委托契约（第十二批）")
@Tag("dev")
class ProcessInstanceDraftRepositoryAdapterBatch12Test {

    @Mock
    private ProcessInstanceDraftMapper processInstanceDraftMapper;

    @InjectMocks
    private ProcessInstanceDraftRepositoryAdapter adapter;

    private static Set<String> instanceFieldNames(Class<?> clazz, String... exclude) {
        Set<String> drop = Set.of(exclude);
        return Arrays.stream(clazz.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .map(Field::getName)
                .filter(n -> !drop.contains(n))
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("领域模型与 PO 字段集差分为零（definition_key→processDefinitionKey 映射除外）")
    void 字段集差分为零() {
        assertThat(instanceFieldNames(ProcessInstanceDraft.class, "processDefinitionKey"))
                .isEqualTo(instanceFieldNames(ProcessInstanceDraftPO.class, "definitionKey"));
    }

    @Test
    @DisplayName("查询整体套 TenantHelper.ignore，十一字段逐列平移，null 回退空列表")
    void 跳租户查询与字段平移() {
        ProcessInstanceDraftPO po = new ProcessInstanceDraftPO();
        po.setId(9L);
        po.setDefinitionKey("leave:2");
        po.setBusinessKey("i-1");
        po.setFormData("{\"f1\":\"v1\"}");
        po.setDraftData("{}");
        po.setCreateUser("u1");
        po.setTenantId(0L);
        po.setCreateBy("system");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 8, 0));
        po.setUpdateBy("u2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 8, 0));

        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(() -> TenantHelper.ignore(any(Supplier.class)))
                    .thenAnswer(inv -> inv.getArgument(0, Supplier.class).get());
            when(processInstanceDraftMapper.selectList(any())).thenReturn(List.of(po));

            List<ProcessInstanceDraft> got = adapter.findByBusinessKeyIgnoreTenant("i-1");

            assertThat(got).hasSize(1);
            ProcessInstanceDraft d = got.get(0);
            assertThat(d.getId()).isEqualTo(9L);
            assertThat(d.getProcessDefinitionKey()).isEqualTo("leave:2");
            assertThat(d.getBusinessKey()).isEqualTo("i-1");
            assertThat(d.getFormData()).isEqualTo("{\"f1\":\"v1\"}");
            assertThat(d.getDraftData()).isEqualTo("{}");
            assertThat(d.getCreateUser()).isEqualTo("u1");
            assertThat(d.getTenantId()).isEqualTo(0L);
            assertThat(d.getCreateBy()).isEqualTo("system");
            assertThat(d.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 0));
            assertThat(d.getUpdateBy()).isEqualTo("u2");
            assertThat(d.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 12, 2, 8, 0));

            tenant.verify(() -> TenantHelper.ignore(any(Supplier.class)));
        }
    }

    @Test
    @DisplayName("Wrapper 为 business_key 等值、Mapper 返回 null 回退空列表")
    void 等值条件与空回退() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(() -> TenantHelper.ignore(any(Supplier.class)))
                    .thenAnswer(inv -> inv.getArgument(0, Supplier.class).get());
            when(processInstanceDraftMapper.selectList(any())).thenReturn(null);
            assertThat(adapter.findByBusinessKeyIgnoreTenant("i-2")).isEmpty();

            ArgumentCaptor<Wrapper<ProcessInstanceDraftPO>> captor = ArgumentCaptor.captor();
            verify(processInstanceDraftMapper).selectList(captor.capture());
            AbstractWrapper<ProcessInstanceDraftPO, ?, ?> w = (AbstractWrapper<ProcessInstanceDraftPO, ?, ?>) captor.getAllValues().get(0);
            String sql = w.getSqlSegment();
            assertThat(sql).contains("business_key");
            assertThat(w.getParamNameValuePairs().values()).contains("i-2");
        }
    }
}
