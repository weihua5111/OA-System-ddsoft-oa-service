package org.flowengine.workflow.infrastructure.workflow.adapter;

import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstCcRepositoryAdapter#findUnreadByUserId} 第十五批委托契约测试
 * （ProcessOperationService.getUnreadCC 端口化的等价证据）。
 *
 * <p>钉死：单参原样转交 {@code selectUnreadByUserId}（未读口径 SQL 由 Mapper 承载），
 * 领域转换复用既有 toDomain 全字段口径（含 SELECT * 带出的联表兼容列）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstCcRepositoryAdapter 未读抄送查询契约（第十五批）")
@Tag("dev")
class InstCcRepositoryAdapterBatch15Test {

    @Mock
    private InstCCMapper instCCMapper;

    @InjectMocks
    private InstCcRepositoryAdapter adapter;

    @Test
    @DisplayName("findUnreadByUserId：原样转交 selectUnreadByUserId 并逐字段转领域模型")
    void 未读查询薄委托() {
        InstCCPO po = new InstCCPO();
        po.setId(11L);
        po.setInstId("inst-1");
        po.setStepId("step-1");
        po.setCcUserId("u-2");
        po.setOpinion("抄送说明");
        po.setCcTime(LocalDateTime.of(2026, 12, 5, 9, 0, 0));
        po.setReadTime(LocalDateTime.of(2026, 12, 5, 10, 0, 0));
        po.setReadStatus(0);
        po.setDelFlag(0);
        when(instCCMapper.selectUnreadByUserId("u-2")).thenReturn(List.of(po));

        List<InstCc> rows = adapter.findUnreadByUserId("u-2");

        assertThat(rows).hasSize(1);
        InstCc cc = rows.get(0);
        assertThat(cc.getId()).isEqualTo(11L);
        assertThat(cc.getInstId()).isEqualTo("inst-1");
        assertThat(cc.getStepId()).isEqualTo("step-1");
        assertThat(cc.getCcUserId()).isEqualTo("u-2");
        assertThat(cc.getOpinion()).isEqualTo("抄送说明");
        assertThat(cc.getCcTime()).isEqualTo(LocalDateTime.of(2026, 12, 5, 9, 0, 0));
        assertThat(cc.getReadTime()).isEqualTo(LocalDateTime.of(2026, 12, 5, 10, 0, 0));
        assertThat(cc.getReadStatus()).isZero();
        assertThat(cc.getDelFlag()).isZero();
        // 只走未读 SQL，不串到全量查询
        verify(instCCMapper).selectUnreadByUserId("u-2");
        verify(instCCMapper, never()).selectByUserId(any());
        verifyNoMoreInteractions(instCCMapper);
    }

    @Test
    @DisplayName("findByUserId / findByInstId：与迁移前 Mapper 方法一一对应（selectByUserId / selectByInstId）")
    void 全量查询绑定不变() {
        when(instCCMapper.selectByUserId("u-2")).thenReturn(List.of());
        when(instCCMapper.selectByInstId("inst-1")).thenReturn(List.of());

        assertThat(adapter.findByUserId("u-2")).isEmpty();
        assertThat(adapter.findByInstId("inst-1")).isEmpty();

        verify(instCCMapper).selectByUserId("u-2");
        verify(instCCMapper).selectByInstId("inst-1");
    }
}
