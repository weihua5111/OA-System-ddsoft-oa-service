package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.config.ExternalConfig;
import org.flowengine.workflow.infrastructure.workflow.mapper.ExternalConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ExternalConfigPO;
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
 * {@link ExternalConfigRepositoryAdapter} 第九批委托契约测试。
 *
 * <p>钉死薄委托（六个方法不调错 Mapper 方法）、PO↔领域全 15 字段逐字等价
 * （字段集差分 + 全字段值往返）、null 语义。读改写路径（updateExternalEnabled）
 * 依赖全字段写回口径与旧 PO 直连一致，漏一列即改行为。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ExternalConfigRepositoryAdapter 委托契约（第九批）")
@Tag("dev")
class ExternalConfigRepositoryAdapterBatch9Test {

    @Mock
    private ExternalConfigMapper externalConfigMapper;

    @InjectMocks
    private ExternalConfigRepositoryAdapter adapter;

    private static ExternalConfigPO fullPo() {
        ExternalConfigPO po = new ExternalConfigPO();
        po.setConfigId("cfg-1");
        po.setExternalSystem("sysA");
        po.setApiKey("ak");
        po.setSecretKey("sk");
        po.setCallbackUrl("http://cb");
        po.setAuthType("api_key");
        po.setAllowedProcIds("[\"p1\"]");
        po.setEnabled(1);
        po.setStatus(2);
        po.setDescription("d");
        po.setDelFlag(0);
        po.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        po.setUpdateTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        po.setCreateBy("u1");
        po.setUpdateBy("u2");
        return po;
    }

    private static void assertAllFields(ExternalConfig d, ExternalConfigPO po) {
        assertThat(d.getConfigId()).isEqualTo(po.getConfigId());
        assertThat(d.getExternalSystem()).isEqualTo(po.getExternalSystem());
        assertThat(d.getApiKey()).isEqualTo(po.getApiKey());
        assertThat(d.getSecretKey()).isEqualTo(po.getSecretKey());
        assertThat(d.getCallbackUrl()).isEqualTo(po.getCallbackUrl());
        assertThat(d.getAuthType()).isEqualTo(po.getAuthType());
        assertThat(d.getAllowedProcIds()).isEqualTo(po.getAllowedProcIds());
        assertThat(d.getEnabled()).isEqualTo(po.getEnabled());
        assertThat(d.getStatus()).isEqualTo(po.getStatus());
        assertThat(d.getDescription()).isEqualTo(po.getDescription());
        assertThat(d.getDelFlag()).isEqualTo(po.getDelFlag());
        assertThat(d.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(d.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(d.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(d.getUpdateBy()).isEqualTo(po.getUpdateBy());
    }

    private static Set<String> instanceFieldNames(Class<?> clazz) {
        return Arrays.stream(clazz.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .map(Field::getName)
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("领域模型与 PO 实例字段集差分为零（15 字段平移，含 updateTime）")
    void 字段集差分为零() {
        assertThat(instanceFieldNames(ExternalConfig.class))
                .isEqualTo(instanceFieldNames(ExternalConfigPO.class));
    }

    @Test
    @DisplayName("findBySystem：selectBySystem 原样转交，PO→领域全 15 字段")
    void findBySystem薄委托与全字段映射() {
        ExternalConfigPO po = fullPo();
        when(externalConfigMapper.selectBySystem("sysA")).thenReturn(po);

        ExternalConfig d = adapter.findBySystem("sysA");

        assertAllFields(d, po);
        verify(externalConfigMapper).selectBySystem("sysA");
        verifyNoMoreInteractions(externalConfigMapper);
    }

    @Test
    @DisplayName("findByApiKey：selectByApiKey 原样转交，未命中返回 null")
    void findByApiKey薄委托与null语义() {
        ExternalConfigPO po = fullPo();
        when(externalConfigMapper.selectByApiKey("ak")).thenReturn(po);
        assertAllFields(adapter.findByApiKey("ak"), po);
        verify(externalConfigMapper).selectByApiKey("ak");

        when(externalConfigMapper.selectByApiKey("none")).thenReturn(null);
        assertThat(adapter.findByApiKey("none")).isNull();
    }

    @Test
    @DisplayName("findById：MP selectById 原样转交，未命中返回 null")
    void findById薄委托() {
        ExternalConfigPO po = fullPo();
        when(externalConfigMapper.selectById("cfg-1")).thenReturn(po);
        assertAllFields(adapter.findById("cfg-1"), po);
        verify(externalConfigMapper).selectById("cfg-1");

        when(externalConfigMapper.selectById("none")).thenReturn(null);
        assertThat(adapter.findById("none")).isNull();
    }

    @Test
    @DisplayName("updateById：领域→PO 全 15 字段写回（读改写不丢列），影响行数透传")
    void updateById全字段写回() {
        ExternalConfig d = ExternalConfig.builder()
                .configId("cfg-1").externalSystem("sysA").apiKey("ak").secretKey("sk")
                .callbackUrl("http://cb").authType("api_key").allowedProcIds("[\"p1\"]")
                .enabled(1).status(2).description("d").delFlag(0)
                .createTime(LocalDateTime.of(2026, 1, 1, 0, 0))
                .updateTime(LocalDateTime.of(2026, 2, 1, 0, 0))
                .createBy("u1").updateBy("u2")
                .build();
        when(externalConfigMapper.updateById(org.mockito.ArgumentMatchers.any(ExternalConfigPO.class))).thenReturn(1);

        assertThat(adapter.updateById(d)).isEqualTo(1);

        ArgumentCaptor<ExternalConfigPO> cap = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).updateById(cap.capture());
        assertAllFields(d, cap.getValue());
    }

    @Test
    @DisplayName("insert：领域→PO 全 15 字段拷贝，MP insert 原样转交")
    void insert全字段拷贝() {
        ExternalConfig d = ExternalConfig.builder().configId("cfg-1").externalSystem("sysA").build();
        when(externalConfigMapper.insert(org.mockito.ArgumentMatchers.any(ExternalConfigPO.class))).thenReturn(1);

        assertThat(adapter.insert(d)).isEqualTo(1);

        ArgumentCaptor<ExternalConfigPO> cap = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).insert(cap.capture());
        assertThat(cap.getValue().getConfigId()).isEqualTo("cfg-1");
        assertThat(cap.getValue().getExternalSystem()).isEqualTo("sysA");
        assertThat(cap.getValue().getApiKey()).isNull();
    }

    @Test
    @DisplayName("deleteById：MP deleteById 原样转交，影响行数透传")
    void deleteById薄委托() {
        when(externalConfigMapper.deleteById("cfg-1")).thenReturn(1);
        assertThat(adapter.deleteById("cfg-1")).isEqualTo(1);
        verify(externalConfigMapper).deleteById("cfg-1");
        verifyNoMoreInteractions(externalConfigMapper);
    }
}