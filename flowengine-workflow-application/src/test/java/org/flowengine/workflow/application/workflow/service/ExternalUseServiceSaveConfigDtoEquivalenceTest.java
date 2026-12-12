package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ExternalConfigSaveDTO;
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
 * ExternalUseService.saveConfig(ExternalConfigSaveDTO) 与 PO 路径等价锁定（wfapi1）。
 *
 * <p>锁点：15 字段显式拷贝差分=0、insert/update 分支判据与 PO 重载逐字一致、
 * UUID/createTime/updateTime 回填口径不变（DTO 传入时间在 insert 分支被 now 覆盖、
 * update 分支 updateTime 被 now 覆盖——与迁移前控制器直绑 PO 的行为逐字相同）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ExternalUseService 保存外部配置 DTO 等价")
@Tag("dev")
class ExternalUseServiceSaveConfigDtoEquivalenceTest {

    @Mock
    private ExternalConfigMapper externalConfigMapper;

    @InjectMocks
    private ExternalUseService service;

    private static ExternalConfigSaveDTO fullDto() {
        ExternalConfigSaveDTO dto = new ExternalConfigSaveDTO();
        dto.setConfigId("cfg-1");
        dto.setExternalSystem("sysA");
        dto.setApiKey("ak");
        dto.setSecretKey("sk");
        dto.setCallbackUrl("http://cb");
        dto.setAuthType("api_key");
        dto.setAllowedProcIds("[\"p1\"]");
        dto.setEnabled(1);
        dto.setStatus(2);
        dto.setDescription("desc");
        dto.setDelFlag(0);
        dto.setCreateTime(LocalDateTime.of(2026, 12, 12, 10, 0, 0));
        dto.setUpdateTime(LocalDateTime.of(2026, 12, 13, 11, 0, 0));
        dto.setCreateBy("u1");
        dto.setUpdateBy("u2");
        return dto;
    }

    @Test
    @DisplayName("update 分支：15 字段拷贝差分=0，仅 updateTime 按 PO 口径回填 now")
    void update分支全字段拷贝() {
        service.saveConfig(fullDto());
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
        // updateTime 按 PO 口径回填 now（覆盖 DTO 传入值），落在当前时刻附近
        assertThat(po.getUpdateTime()).isNotEqualTo(LocalDateTime.of(2026, 12, 13, 11, 0, 0));
        assertThat(po.getUpdateTime()).isAfter(LocalDateTime.now().minusMinutes(5));
        assertThat(po.getUpdateTime()).isBefore(LocalDateTime.now().plusMinutes(5));
        assertThat(po.getCreateBy()).isEqualTo("u1");
        assertThat(po.getUpdateBy()).isEqualTo("u2");
    }

    @Test
    @DisplayName("insert 分支：configId 为 null 时回填 UUID 与 createTime（DTO 传入时间被覆盖，PO 口径）")
    void insert分支configId为null() {
        ExternalConfigSaveDTO dto = fullDto();
        dto.setConfigId(null);
        service.saveConfig(dto);
        ArgumentCaptor<ExternalConfigPO> captor = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).insert(captor.capture());
        verify(externalConfigMapper, never()).updateById(any(ExternalConfigPO.class));
        ExternalConfigPO po = captor.getValue();
        assertThat(po.getConfigId()).isNotBlank();
        // createTime 按 PO 口径回填 now（覆盖 DTO 传入值），落在当前时刻附近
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
    @DisplayName("insert 分支：configId 为空串同样走 insert（与 PO 重载判据逐字一致）")
    void insert分支configId为空串() {
        ExternalConfigSaveDTO dto = fullDto();
        dto.setConfigId("");
        service.saveConfig(dto);
        verify(externalConfigMapper).insert(any(ExternalConfigPO.class));
        verify(externalConfigMapper, never()).updateById(any(ExternalConfigPO.class));
    }

    @Test
    @DisplayName("DTO 路径与 PO 路径落库字段等价（除 UUID/时间回填外逐字相同）")
    void dto与po路径等价() {
        ExternalConfigSaveDTO dto = fullDto();
        dto.setConfigId(null);
        service.saveConfig(dto);
        ArgumentCaptor<ExternalConfigPO> dtoCaptor = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).insert(dtoCaptor.capture());

        ExternalConfigPO direct = new ExternalConfigPO();
        direct.setExternalSystem("sysA");
        direct.setApiKey("ak");
        direct.setSecretKey("sk");
        direct.setCallbackUrl("http://cb");
        direct.setAuthType("api_key");
        direct.setAllowedProcIds("[\"p1\"]");
        direct.setEnabled(1);
        direct.setStatus(2);
        direct.setDescription("desc");
        direct.setDelFlag(0);
        direct.setCreateBy("u1");
        direct.setUpdateBy("u2");
        service.saveConfigPo(direct);
        ArgumentCaptor<ExternalConfigPO> poCaptor = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper, org.mockito.Mockito.times(2)).insert(poCaptor.capture());

        ExternalConfigPO viaDto = dtoCaptor.getValue();
        ExternalConfigPO viaPo = poCaptor.getValue();
        assertThat(viaDto.getExternalSystem()).isEqualTo(viaPo.getExternalSystem());
        assertThat(viaDto.getApiKey()).isEqualTo(viaPo.getApiKey());
        assertThat(viaDto.getSecretKey()).isEqualTo(viaPo.getSecretKey());
        assertThat(viaDto.getCallbackUrl()).isEqualTo(viaPo.getCallbackUrl());
        assertThat(viaDto.getAuthType()).isEqualTo(viaPo.getAuthType());
        assertThat(viaDto.getAllowedProcIds()).isEqualTo(viaPo.getAllowedProcIds());
        assertThat(viaDto.getEnabled()).isEqualTo(viaPo.getEnabled());
        assertThat(viaDto.getStatus()).isEqualTo(viaPo.getStatus());
        assertThat(viaDto.getDescription()).isEqualTo(viaPo.getDescription());
        assertThat(viaDto.getDelFlag()).isEqualTo(viaPo.getDelFlag());
        assertThat(viaDto.getCreateBy()).isEqualTo(viaPo.getCreateBy());
        assertThat(viaDto.getUpdateBy()).isEqualTo(viaPo.getUpdateBy());
        assertThat(viaDto.getConfigId()).isNotBlank();
        assertThat(viaPo.getConfigId()).isNotBlank();
        assertThat(viaDto.getCreateTime()).isNotNull();
        assertThat(viaPo.getCreateTime()).isNotNull();
    }
}