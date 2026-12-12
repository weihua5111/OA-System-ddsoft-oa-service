package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ExternalConfigSaveDTO;
import org.flowengine.workflow.domain.model.config.ExternalConfigSaveData;
import org.flowengine.workflow.domain.repository.ExternalConfigSaveRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * ExternalUseService.saveConfig(ExternalConfigSaveDTO) 委托锁定（wfapi1 M3 批次）。
 *
 * <p>落库转换与 insert/update 分支已收进 ExternalConfigSaveRepositoryAdapter
 * （字段拷贝/分支/时间回填锁点由适配器契约测试承接）；本测试锁应用层职责：
 * ① DTO 原样透传端口不做加工；② DTO 实现领域接口（适配器面向接口转换的前提）；
 * ③ 保存路径不再直连 ExternalConfigMapper。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ExternalUseService 保存外部配置委托端口")
@Tag("dev")
class ExternalUseServiceSaveConfigDtoEquivalenceTest {

    @Mock
    private ExternalConfigSaveRepository externalConfigSaveRepository;

    @Mock
    private org.flowengine.workflow.infrastructure.workflow.mapper.ExternalConfigMapper externalConfigMapper;

    @InjectMocks
    private ExternalUseService service;

    @Test
    @DisplayName("saveConfig：DTO 原样透传端口，保存路径不直连 Mapper")
    void dto原样透传端口() {
        ExternalConfigSaveDTO dto = new ExternalConfigSaveDTO();
        dto.setConfigId("cfg-1");
        dto.setExternalSystem("sysA");
        service.saveConfig(dto);
        verify(externalConfigSaveRepository).save(dto);
        verifyNoInteractions(externalConfigMapper);
    }

    @Test
    @DisplayName("DTO 实现领域接口 ExternalConfigSaveData（适配器面向接口转换的前提）")
    void dto实现领域接口() {
        assertThat(new ExternalConfigSaveDTO()).isInstanceOf(ExternalConfigSaveData.class);
    }
}