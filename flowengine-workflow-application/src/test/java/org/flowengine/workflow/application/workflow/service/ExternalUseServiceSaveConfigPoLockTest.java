package org.flowengine.workflow.application.workflow.service;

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
 * ExternalUseService.saveConfigPo(ExternalConfigPO) 行为锁定（wfapi1 重构前先写先绿）。
 *
 * <p>锁点：configId 空/空白走 insert（UUID 回填 + createTime 回填）、
 * 非空走 update（updateTime 回填）、同一 PO 实例直达 Mapper。
 * 新增 DTO 重载后本测试一字不改复验 PO 路径未被扰动。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ExternalUseService 保存外部配置 PO 路径")
@Tag("dev")
class ExternalUseServiceSaveConfigPoLockTest {

    @Mock
    private ExternalConfigMapper externalConfigMapper;

    @InjectMocks
    private ExternalUseService service;

    @Test
    @DisplayName("configId 为 null 时走 insert 并回填 UUID 与 createTime")
    void configId为null走insert() {
        ExternalConfigPO po = new ExternalConfigPO();
        po.setExternalSystem("sysA");
        service.saveConfigPo(po);
        assertThat(po.getConfigId()).isNotBlank();
        assertThat(po.getCreateTime()).isNotNull();
        verify(externalConfigMapper).insert(po);
        verify(externalConfigMapper, never()).updateById(any(ExternalConfigPO.class));
    }

    @Test
    @DisplayName("configId 为空串时同样走 insert")
    void configId为空串走insert() {
        ExternalConfigPO po = new ExternalConfigPO();
        po.setConfigId("");
        service.saveConfigPo(po);
        assertThat(po.getConfigId()).isNotBlank();
        assertThat(po.getCreateTime()).isNotNull();
        verify(externalConfigMapper).insert(po);
    }

    @Test
    @DisplayName("configId 非空时走 update 并回填 updateTime，configId 不被改写")
    void configId非空走update() {
        ExternalConfigPO po = new ExternalConfigPO();
        po.setConfigId("cfg-1");
        po.setExternalSystem("sysA");
        service.saveConfigPo(po);
        assertThat(po.getConfigId()).isEqualTo("cfg-1");
        assertThat(po.getUpdateTime()).isNotNull();
        verify(externalConfigMapper).updateById(po);
        verify(externalConfigMapper, never()).insert(any(ExternalConfigPO.class));
    }

    @Test
    @DisplayName("调用方传入的 createTime/updateTime 不被 PO 路径覆盖（update 分支仅回填 updateTime）")
    void update分支时间口径() {
        ExternalConfigPO po = new ExternalConfigPO();
        po.setConfigId("cfg-2");
        LocalDateTime old = LocalDateTime.of(2020, 1, 1, 0, 0, 0);
        po.setCreateTime(old);
        service.saveConfigPo(po);
        assertThat(po.getCreateTime()).isEqualTo(old);
        ArgumentCaptor<ExternalConfigPO> captor = ArgumentCaptor.forClass(ExternalConfigPO.class);
        verify(externalConfigMapper).updateById(captor.capture());
        assertThat(captor.getValue()).isSameAs(po);
    }
}