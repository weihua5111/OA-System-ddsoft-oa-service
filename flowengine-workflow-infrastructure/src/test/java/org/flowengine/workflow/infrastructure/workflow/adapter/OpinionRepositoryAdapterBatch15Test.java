package org.flowengine.workflow.infrastructure.workflow.adapter;

import org.flowengine.workflow.domain.model.opinion.OpinionWrite;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link OpinionRepositoryAdapter#insertSelective} /
 * {@link OpinionRepositoryAdapter#insertFullColumns} 第十五批委托契约测试。
 *
 * <p>钉死与迁移前各调用点直连 {@code OpinionMapper} 的逐字等价：
 * 六个任务操作服务（加签/减签/转发/转交/驳回/撤回/批量代理）走 BaseMapper.insert
 * （null 列省略、opinionId 不 set 则该列 null）；handle 系列与 addTempSignUser 链路走
 * insertOpinion 自定义 SQL（显式列集）。两通道共用同一个 PO 重建器，
 * 差异只在最终调用的 Mapper 方法，两个方法互不串台。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OpinionRepositoryAdapter 任务意见写入契约（第十五批）")
@Tag("dev")
class OpinionRepositoryAdapterBatch15Test {

    @Mock
    private OpinionMapper opinionMapper;

    @InjectMocks
    private OpinionRepositoryAdapter adapter;

    /** 任务操作六字段口径（addSign/removeSign/forward/reject/withdraw/delegate 共用 setter 集）。 */
    private static OpinionWrite sixField(String typeCode) {
        OpinionWrite w = new OpinionWrite();
        w.setInstId("INST-1");
        w.setStepId("STEP-1");
        w.setUserId("1001");
        w.setContent("意见内容");
        w.setOpinionTypeStr(typeCode);
        w.setCreateTime(LocalDateTime.of(2026, 12, 13, 9, 0));
        return w;
    }

    private static void assertSixFieldsAndRestNull(OpinionPO po) {
        assertThat(po.getInstId()).isEqualTo("INST-1");
        assertThat(po.getStepId()).isEqualTo("STEP-1");
        assertThat(po.getUserId()).isEqualTo("1001");
        assertThat(po.getContent()).isEqualTo("意见内容");
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 13, 9, 0));
        // 调用点从不 setOpinionId → 投影值 null → PO 兜底 setter 不触发 → 列省略
        assertThat(po.getOpinionId()).isNull();
        assertThat(po.getId()).isNull();
        assertThat(po.getLoginName()).isNull();
        assertThat(po.getUserName()).isNull();
        assertThat(po.getApprover()).isNull();
        assertThat(po.getApproverName()).isNull();
        assertThat(po.getDepartment()).isNull();
        assertThat(po.getStartTime()).isNull();
        assertThat(po.getPostTime()).isNull();
        assertThat(po.getProgress()).isNull();
        assertThat(po.getEfficiency()).isNull();
        assertThat(po.getForceStatus()).isNull();
        assertThat(po.getApprovalResult()).isNull();
        assertThat(po.getDelFlag()).isNull();
        assertThat(po.getType()).isNull();
        assertThat(po.getAttachments()).isNull();
        assertThat(po.getScore()).isNull();
        assertThat(po.getTaskId()).isNull();
        assertThat(po.getNodeType()).isNull();
        assertThat(po.getTenantId()).isNull();
    }

    @Test
    @DisplayName("insertSelective：六字段口径逐字重建 PO，reject→4，走 BaseMapper.insert 不走 insertOpinion")
    void 六字段口径走BaseMapper插入() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenReturn(1);

        assertThat(adapter.insertSelective(sixField("reject"))).isEqualTo(1);

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper).insert(captor.capture());
        assertSixFieldsAndRestNull(captor.getValue());
        assertThat(captor.getValue().getOpinionType()).isEqualTo(4);
        verify(opinionMapper, never()).insertOpinion(any(OpinionPO.class));
        verifyNoMoreInteractions(opinionMapper);
    }

    @Test
    @DisplayName("insertSelective：类型代码 addSign=8 / removeSign=9 / forward=7 / withdraw=6 / delegate=10")
    void 各类型代码转换与PO单点一致() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenReturn(1);

        for (String code : new String[]{"addSign", "removeSign", "forward", "withdraw", "delegate"}) {
            adapter.insertSelective(sixField(code));
        }

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper, org.mockito.Mockito.times(5)).insert(captor.capture());
        assertThat(captor.getAllValues()).extracting(OpinionPO::getOpinionType)
                .containsExactly(8, 9, 7, 6, 10);
    }

    @Test
    @DisplayName("insertSelective：未调用 setOpinionTypeStr 时 opinion_type 列保持 null（不落 0）")
    void 未调用类型setter保持null() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenReturn(1);
        OpinionWrite w = new OpinionWrite();
        w.setInstId("INST-1");
        w.setContent("只有实例与内容");

        adapter.insertSelective(w);

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper).insert(captor.capture());
        assertThat(captor.getValue().getOpinionType()).isNull();
        assertThat(captor.getValue().getInstId()).isEqualTo("INST-1");
    }

    @Test
    @DisplayName("insertSelective：setOpinionTypeStr(null) 调用过也落 0（区分「调用传null」与「未调用」）")
    void 调用传null落零() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenReturn(1);
        OpinionWrite w = sixField(null);

        adapter.insertSelective(w);

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper).insert(captor.capture());
        assertThat(captor.getValue().getOpinionType()).isZero();
    }

    @Test
    @DisplayName("insertFullColumns：handle* 链路（fillOpinionOperator 补齐五列 + opinionId UUID 兜底）走 insertOpinion")
    void handle链路走显式列集() {
        when(opinionMapper.insertOpinion(any(OpinionPO.class))).thenReturn(1);
        OpinionWrite w = new OpinionWrite();
        w.setStepId("STEP-1");
        w.setInstId("INST-1");
        // fillOpinionOperator 口径：opinionId 空 → setOpinionId(null) 触发 UUID 兜底
        w.setOpinionId(null);
        w.setUserId("1001");
        w.setLoginName("1001");
        w.setApprover("1001");
        w.setUserName("张三");
        w.setApproverName("张三");
        w.setContent("任务转交给: 李四");
        w.setOpinionTypeStr("delegate");
        w.setCreateTime(LocalDateTime.of(2026, 12, 13, 9, 0));

        assertThat(adapter.insertFullColumns(w)).isEqualTo(1);

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper).insertOpinion(captor.capture());
        OpinionPO po = captor.getValue();
        assertThat(po.getOpinionId()).hasSize(32).doesNotContain("-");
        assertThat(po.getLoginName()).isEqualTo("1001");
        assertThat(po.getUserName()).isEqualTo("张三");
        assertThat(po.getApprover()).isEqualTo("1001");
        assertThat(po.getApproverName()).isEqualTo("张三");
        assertThat(po.getOpinionType()).isEqualTo(10);
        assertThat(po.getTaskId()).isNull();
        assertThat(po.getAttachments()).isNull();
        verify(opinionMapper, never()).insert(any(OpinionPO.class));
        verifyNoMoreInteractions(opinionMapper);
    }

    @Test
    @DisplayName("insertSelective：协同会签口径（显式 opinionId + NOT NULL 列全量赋值）逐字段落 PO")
    void 协同会签口径全字段() {
        when(opinionMapper.insert(any(OpinionPO.class))).thenReturn(1);
        OpinionWrite w = new OpinionWrite();
        String fixedId = "a".repeat(32);
        w.setOpinionId(fixedId);
        w.setStepId("STEP-1");
        w.setInstId("INST-1");
        w.setUserId("1001");
        w.setLoginName("1001");
        w.setUserName("张三");
        w.setApprover("1001");
        w.setApproverName("张三");
        w.setContent("会签意见");
        w.setOpinionTypeStr("approve");
        w.setApprovalResult(1);
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 9, 0);
        w.setDepartment("");
        w.setStartTime(now);
        w.setPostTime(now);
        w.setCreateTime(now);
        w.setProgress("");
        w.setEfficiency(0);
        w.setForceStatus(0);
        w.setDelFlag(0);
        w.setType("host");

        adapter.insertSelective(w);

        ArgumentCaptor<OpinionPO> captor = ArgumentCaptor.forClass(OpinionPO.class);
        verify(opinionMapper).insert(captor.capture());
        OpinionPO po = captor.getValue();
        // 显式非空 opinionId 原样携带，不触发二次兜底
        assertThat(po.getOpinionId()).isEqualTo(fixedId);
        assertThat(po.getOpinionType()).isEqualTo(3);
        assertThat(po.getApprovalResult()).isEqualTo(1);
        assertThat(po.getDepartment()).isEmpty();
        assertThat(po.getProgress()).isEmpty();
        assertThat(po.getEfficiency()).isZero();
        assertThat(po.getForceStatus()).isZero();
        assertThat(po.getDelFlag()).isZero();
        assertThat(po.getType()).isEqualTo("host");
        assertThat(po.getStartTime()).isEqualTo(now);
        assertThat(po.getPostTime()).isEqualTo(now);
    }

    @Test
    @DisplayName("OpinionWrite.setOpinionId：null/空串→32位无横线UUID，非空原样保留（与 PO 兜底逐字一致）")
    void 域模型opinionId兜底口径() {
        OpinionWrite nullId = new OpinionWrite();
        nullId.setOpinionId(null);
        assertThat(nullId.getOpinionId()).hasSize(32).doesNotContain("-");

        OpinionWrite emptyId = new OpinionWrite();
        emptyId.setOpinionId("");
        assertThat(emptyId.getOpinionId()).hasSize(32).doesNotContain("-");

        OpinionWrite keep = new OpinionWrite();
        keep.setOpinionId("op-fixed");
        assertThat(keep.getOpinionId()).isEqualTo("op-fixed");
    }
}
