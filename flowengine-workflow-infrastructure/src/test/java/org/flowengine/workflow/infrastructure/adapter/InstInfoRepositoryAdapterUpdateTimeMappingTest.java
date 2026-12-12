package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InstInfoRepositoryAdapter#toDomain} 补齐 updateTime 映射的行为锁定。
 *
 * <p>存量缺陷：toDomain 漏映射 updateTime，致 ProcessInstanceQueryService:440 vo.updateTime 恒 null。
 * 修复后读侧映射 updateTime；写回侧无漂移（InstInfoPO 无 FieldFill/不继承 BaseEntity，MP 自动填充不生效；
 * updateByInstId 的 COALESCE 调用方显式 setUpdateTime(now)；updateById 读改写为原值回写）。
 * 本测试钉死：① findByInstId 映射 updateTime；② 读改写往返 updateTime 原值回写（含 updateTime 字段集差分=0）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter toDomain 补齐 updateTime 映射")
@Tag("dev")
class InstInfoRepositoryAdapterUpdateTimeMappingTest {

    private static final String INST_ID = "inst-001";
    private static final LocalDateTime UPDATE_TIME = LocalDateTime.of(2026, 12, 1, 8, 30);

    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstInfoRepositoryAdapter adapter;

    private static InstInfoPO po() {
        InstInfoPO po = new InstInfoPO();
        po.setId(1L);
        po.setInstId(INST_ID);
        po.setName("请假申请");
        po.setStatus(1);
        po.setDeleteStatus(0);
        po.setDelFlag(0);
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 8, 0));
        po.setUpdateTime(UPDATE_TIME);
        return po;
    }

    @Test
    @DisplayName("findByInstId：toDomain 映射 updateTime，不再恒 null")
    void findByInstId应映射updateTime() {
        when(instInfoMapper.selectByInstId(INST_ID)).thenReturn(po());

        InstInfo info = adapter.findByInstId(INST_ID).orElseThrow();

        assertThat(info.getUpdateTime()).isEqualTo(UPDATE_TIME);
        assertThat(info.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 0));
    }

    @Test
    @DisplayName("读改写往返：服务未改 updateTime 时原值回写（含 updateTime 的字段集差分=0）")
    void 读改写往返updateTime原值回写() {
        when(instInfoMapper.selectByInstId(INST_ID)).thenReturn(po());
        when(instInfoMapper.updateById(any(InstInfoPO.class))).thenReturn(1);

        InstInfo info = adapter.findByInstId(INST_ID).orElseThrow();
        // 服务只改业务字段，不触碰 updateTime（模拟 UrgencyApplicationService 读改写口径）
        info.setStatus(2);
        assertThat(adapter.updateById(info)).isEqualTo(1);

        ArgumentCaptor<InstInfoPO> captor = ArgumentCaptor.forClass(InstInfoPO.class);
        verify(instInfoMapper).updateById(captor.capture());
        InstInfoPO written = captor.getValue();
        // 修复前 toDomain 漏映射 → written.updateTime 恒 null；修复后原值回写，行终态不变
        assertThat(written.getUpdateTime()).isEqualTo(UPDATE_TIME);
        assertThat(written.getStatus()).isEqualTo(2);
        assertThat(written.getInstId()).isEqualTo(INST_ID);
    }
}