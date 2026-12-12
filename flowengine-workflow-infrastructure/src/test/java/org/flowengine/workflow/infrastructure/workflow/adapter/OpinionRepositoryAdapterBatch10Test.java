package org.flowengine.workflow.infrastructure.workflow.adapter;

import org.flowengine.workflow.domain.model.opinion.TimingSubmitOpinion;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link OpinionRepositoryAdapter#insertForTimingSubmit} 第十批委托契约测试。
 *
 * <p>钉死与迁移前 TimingSubmitApplicationService.saveOpinion 直连
 * {@code OpinionMapper.insert(OpinionPO)} 的逐字等价：
 * 只设置六个字段、opinionTypeCode 经 PO setter 转换（reject→4，pass/未知/null→0）、
 * <b>opinionId 保持 null</b>（不触发 PO 兜底 UUID setter）、其余列全 null、
 * 走 BaseMapper.insert 而非 insertOpinion 自定义 SQL、异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OpinionRepositoryAdapter 定时提交意见写入契约（第十批）")
@Tag("dev")
class OpinionRepositoryAdapterBatch10Test {

    @Mock
    private OpinionMapper opinionMapper;

    @InjectMocks
    private OpinionRepositoryAdapter adapter;

    private static TimingSubmitOpinion opinion(String typeCode) {
        return new TimingSubmitOpinion("INST-1", "STEP-1", "1001", "同意", typeCode,
                LocalDateTime.of(2026, 12, 13, 9, 0));
    }

    private static void assertSixFieldsAndRestNull(OpinionPO po) {
        assertThat(po.getInstId()).isEqualTo("INST-1");
        assertThat(po.getStepId()).isEqualTo("STEP-1");
        assertThat(po.getUserId()).isEqualTo("1001");
        assertThat(po.getContent()).isEqualTo("同意");
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 13, 9, 0));
        // opinionId 从不设置（不触发兜底 UUID），其余列保持 null 不参与插入
        assertThat(po.getOpinionId()).isNull();
        assertThat(po.getId()).isNull();
        assertThat(po.getLoginName()).isNull();
        assertThat(po.getUserName()).isNull();
        assertThat(po.getDepartment()).isNull();
        assertThat(po.getStartTime()).isNull();
        assertThat(po.getPostTime()).isNull();
        assertThat(po.getProgress()).isNull();
        assertThat(po.getEfficiency()).isNull();
        assertThat(po.getForceStatus()).isNull();
        assertThat(po.getApprovalResult()).isNull();
        assertThat(po.getDelFlag()).isNull();
        assertThat(po.getAttachments()).isNull();
        assertThat(po.getScore()).isNull();
        assertThat(po.getScoreUserId()).isNull();
        assertThat(po.getScoreTime()).isNull();
        assertThat(po.getTaskId()).isNull();
        assertThat(po.getStepName()).isNull();
        assertThat(po.getApprover()).isNull();
        assertThat(po.getApproverName()).isNull();
        assertThat(po.getType()).isNull();
        assertThat(po.getOpinion()).isNull();
        assertThat(po.getResult()).isNull();
        assertThat(po.getApproveTime()).isNull();
        assertThat(po.getNodeType()).isNull();
        assertThat(po.getTaskType()).isNull();
        assertThat(po.getBusinessKey()).isNull();
        assertThat(po.getBusinessType()).isNull();
        assertThat(po.getTenantId()).isNull();
    }

    @Test
    @DisplayName("reject 代码经 PO setter 转 opinionType=4，六字段外全 null，走 BaseMapper.insert")
    void reject类型转换与字段集() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenReturn(1);

        assertThat(adapter.insertForTimingSubmit(opinion("reject"))).isEqualTo(1);

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper).insert(captor.capture());
        assertSixFieldsAndRestNull(captor.getValue());
        assertThat(captor.getValue().getOpinionType()).isEqualTo(4);
        verify(opinionMapper, never()).insertOpinion(any(OpinionPO.class));
        verifyNoMoreInteractions(opinionMapper);
    }

    @Test
    @DisplayName("pass/未知代码/null 均落 opinionType=0（存量口径保持，null 不 NPE）")
    void pass未知null均落零() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenReturn(1);

        for (String code : new String[]{"pass", "weird", null}) {
            adapter.insertForTimingSubmit(opinion(code));
        }

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper, org.mockito.Mockito.times(3)).insert(captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(po -> {
            assertThat(po.getOpinionType()).isZero();
            assertThat(po.getOpinionId()).isNull();
        });
    }

    @Test
    @DisplayName("approve 代码转 opinionType=3（映射表与 PO 常量对齐）")
    void approve类型转换() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenReturn(1);

        adapter.insertForTimingSubmit(opinion("approve"));

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper).insert(captor.capture());
        assertThat(captor.getValue().getOpinionType()).isEqualTo(3);
    }

    @Test
    @DisplayName("Mapper 异常原样上抛，不吞不兜底")
    void 异常不吞() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> adapter.insertForTimingSubmit(opinion("reject")))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }
}