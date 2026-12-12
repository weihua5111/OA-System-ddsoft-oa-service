package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.config.ExternalConfigSaveData;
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

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * ExternalConfigSaveRepositoryAdapter 契约锁定（wfapi1 M3 批次）。
 *
 * <p>承接原 ExternalUseServiceSaveConfigPoLockTest 与
 * ExternalUseServiceSaveConfigDtoEquivalenceTest 的全部锁点（落库转换与
 * insert/update 分支自应用层原样收编进本适配器）：
 * 15 字段显式拷贝差分=0、configId null/空串走 insert（UUID+createTime 回填 now）、
 * 非空走 updateById（仅 updateTime 回填 now、configId/createTime 不被改写）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("外部配置保存适配器契约（wfapi1）")
@Tag("dev")
class ExternalConfigSaveRepositoryAdapterTest {

    @Mock
    private ExternalConfigMapper externalConfigMapper;

    @InjectMocks
    private ExternalConfigSaveRepositoryAdapter adapter;

    /** 领域视图测试夹具（与 ExternalConfigSaveDTO 字段集一致；infra 测试不引用应用层 DTO）。 */
    private static final class SaveDataFixture implements ExternalConfigSaveData {
        private String configId;
        private String externalSystem;
        private String apiKey;
        private String secretKey;
        private String callbackUrl;
        private String authType;
        private String allowedProcIds;
        private Integer enabled;
        private Integer status;
        private String description;
        private Integer delFlag;
        private LocalDateTime createTime;
        private LocalDateTime updateTime;
        private String createBy;
        private String updateBy;

        @Override public String getConfigId() { return configId; }
        @Override public String getExternalSystem() { return externalSystem; }
        @Override public String getApiKey() { return apiKey; }
        @Override public String getSecretKey() { return secretKey; }
        @Override public String getCallbackUrl() { return callbackUrl; }
        @Override public String getAuthType() { return authType; }
        @Override public String getAllowedProcIds() { return allowedProcIds; }
        @Override public Integer getEnabled() { return enabled; }
        @Override public Integer getStatus() { return status; }
        @Override public String getDescription() { return description; }
        @Override public Integer getDelFlag() { return delFlag; }
        @Override public LocalDateTime getCreateTime() { return createTime; }
        @Override public LocalDateTime getUpdateTime() { return updateTime; }
        @Override public String getCreateBy() { return createBy; }
        @Override public String getUpdateBy() { return updateBy; }
    }

    private static SaveDataFixture fullData() {
        SaveDataFixture d = new SaveDataFixture();
        d.configId = "cfg-1";
        d.externalSystem = "sysA";
        d.apiKey = "ak";
        d.secretKey = "sk";
        d.callbackUrl = "http://cb";
        d.authType = "api_key";
        d.allowedProcIds = "[\"p1\"]";
        d.enabled = 1;
        d.status = 2;
        d.description = "desc";
        d.delFlag = 0;
        d.createTime = LocalDateTime.of(2026, 12, 12, 10, 0, 0);
        d.updateTime = LocalDateTime.of(2026, 12, 13, 11, 0, 0);
        d.createBy = "u1";
        d.updateBy = "u2";
        return d;
    }

    @Test
    @DisplayName("update 分支：15 字段拷贝差分=0，仅 updateTime 回填 now，configId/createTime 不被改写")
    void update分支全字段拷贝() {
        adapter.save(fullData());
        ArgumentCaptor<ExternalConfigPO> captor = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).updateById(captor.capture());
        verify(externalConfigMapper, never()).insert(any(ExternalConfigPO.class));
        ExternalConfigPO po = captor.getValue();
        assertThat(po.getConfigId()).isEqualTo("cfg-1");
        assertThat(po.getExternalSystem()).isEqualTo("sysA");
        assertThat(po.getApiKey()).isEqualTo("ak");
        assertThat(po.getSecretKey()).isEqualTo("sk");
        assertThat(po.getCallbackUrl()).isEqualTo("http://cb");
        assertThat(po.getAuthType()).isEqualTo("api_key");
        assertThat(po.getAllowedProcIds()).isEqualTo("[\"p1\"]");
        assertThat(po.getEnabled()).isEqualTo(1);
        assertThat(po.getStatus()).isEqualTo(2);
        assertThat(po.getDescription()).isEqualTo("desc");
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0, 0));
        assertThat(po.getUpdateTime()).isNotEqualTo(LocalDateTime.of(2026, 12, 13, 11, 0, 0));
        assertThat(po.getUpdateTime()).isAfter(LocalDateTime.now().minusMinutes(5));
        assertThat(po.getUpdateTime()).isBefore(LocalDateTime.now().plusMinutes(5));
        assertThat(po.getCreateBy()).isEqualTo("u1");
        assertThat(po.getUpdateBy()).isEqualTo("u2");
    }

    @Test
    @DisplayName("insert 分支：configId 为 null 时回填 UUID 与 createTime（传入时间被覆盖，PO 口径）")
    void insert分支configId为null() {
        SaveDataFixture d = fullData();
        d.configId = null;
        adapter.save(d);
        ArgumentCaptor<ExternalConfigPO> captor = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).insert(captor.capture());
        verify(externalConfigMapper, never()).updateById(any(ExternalConfigPO.class));
        ExternalConfigPO po = captor.getValue();
        assertThat(po.getConfigId()).isNotBlank();
        assertThat(po.getCreateTime()).isNotEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0, 0));
        assertThat(po.getCreateTime()).isAfter(LocalDateTime.now().minusMinutes(5));
        assertThat(po.getCreateTime()).isBefore(LocalDateTime.now().plusMinutes(5));
        assertThat(po.getExternalSystem()).isEqualTo("sysA");
        assertThat(po.getAuthType()).isEqualTo("api_key");
        assertThat(po.getAllowedProcIds()).isEqualTo("[\"p1\"]");
        assertThat(po.getEnabled()).isEqualTo(1);
        assertThat(po.getStatus()).isEqualTo(2);
        assertThat(po.getCreateBy()).isEqualTo("u1");
        assertThat(po.getUpdateBy()).isEqualTo("u2");
    }

    @Test
    @DisplayName("insert 分支：configId 为空串同样走 insert（判据逐字保持）")
    void insert分支configId为空串() {
        SaveDataFixture d = fullData();
        d.configId = "";
        adapter.save(d);
        ArgumentCaptor<ExternalConfigPO> captor = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).insert(captor.capture());
        verify(externalConfigMapper, never()).updateById(any(ExternalConfigPO.class));
        assertThat(captor.getValue().getConfigId()).isNotBlank();
        assertThat(captor.getValue().getCreateTime()).isNotNull();
    }

    @Test
    @DisplayName("update 分支：调用方传入的 createTime 不被覆盖（仅回填 updateTime）")
    void update分支时间口径() {
        SaveDataFixture d = fullData();
        d.configId = "cfg-2";
        LocalDateTime old = LocalDateTime.of(2020, 1, 1, 0, 0, 0);
        d.createTime = old;
        adapter.save(d);
        ArgumentCaptor<ExternalConfigPO> captor = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).updateById(captor.capture());
        assertThat(captor.getValue().getConfigId()).isEqualTo("cfg-2");
        assertThat(captor.getValue().getCreateTime()).isEqualTo(old);
        assertThat(captor.getValue().getUpdateTime()).isNotNull();
    }
}