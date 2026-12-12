package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.user.TempSignUser;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * wfapi1 M3 批次：TempSignUserRepository 门面读侧两新方法的适配器契约。
 *
 * <p>锁三件事：① 单参原样转交对应 Mapper 自定义 SQL；② Mapper 返回 null 原样
 * 返回 null（薄委托不做兜底替换）；③ 逐行 23 字段 PO→域模型全量转换不丢列。
 */
@Tag("dev")
@DisplayName("临时会签门面读侧端口适配器契约（wfapi1）")
class TempSignUserRepositoryAdapterWfapi1Test {

    private final TempSignUserMapper mapper = mock(TempSignUserMapper.class);
    private final TempSignUserRepositoryAdapter adapter = new TempSignUserRepositoryAdapter(mapper);

    private static TempSignUserPO fullPo() {
        TempSignUserPO po = new TempSignUserPO();
        po.setId(9L);
        po.setTempSignUserId("tsu-9");
        po.setInstId("inst-9");
        po.setProcKey("pk9");
        po.setStepId("step-9");
        po.setStepName("步骤九");
        po.setUserId("u9");
        po.setUserName("用户九");
        po.setTaskId("task-9");
        po.setParentTaskId("task-8");
        po.setAddUserId("u8");
        po.setAddUserName("用户八");
        po.setAddTime(LocalDateTime.of(2026, 12, 12, 1, 0));
        po.setDealStatus(0);
        po.setDealTime(LocalDateTime.of(2026, 12, 12, 2, 0));
        po.setDealOpinion("意见九");
        po.setApprovalResult(2);
        po.setValidStatus(1);
        po.setAffectFlow(1);
        po.setRemark("备注九");
        po.setDelFlag(0);
        po.setCreateTime(LocalDateTime.of(2026, 12, 12, 3, 0));
        po.setUpdateTime(LocalDateTime.of(2026, 12, 12, 4, 0));
        return po;
    }

    private static void assertAllFields(TempSignUserPO po, TempSignUser row) {
        assertEquals(po.getId(), row.getId());
        assertEquals(po.getTempSignUserId(), row.getTempSignUserId());
        assertEquals(po.getInstId(), row.getInstId());
        assertEquals(po.getProcKey(), row.getProcKey());
        assertEquals(po.getStepId(), row.getStepId());
        assertEquals(po.getStepName(), row.getStepName());
        assertEquals(po.getUserId(), row.getUserId());
        assertEquals(po.getUserName(), row.getUserName());
        assertEquals(po.getTaskId(), row.getTaskId());
        assertEquals(po.getParentTaskId(), row.getParentTaskId());
        assertEquals(po.getAddUserId(), row.getAddUserId());
        assertEquals(po.getAddUserName(), row.getAddUserName());
        assertEquals(po.getAddTime(), row.getAddTime());
        assertEquals(po.getDealStatus(), row.getDealStatus());
        assertEquals(po.getDealTime(), row.getDealTime());
        assertEquals(po.getDealOpinion(), row.getDealOpinion());
        assertEquals(po.getApprovalResult(), row.getApprovalResult());
        assertEquals(po.getValidStatus(), row.getValidStatus());
        assertEquals(po.getAffectFlow(), row.getAffectFlow());
        assertEquals(po.getRemark(), row.getRemark());
        assertEquals(po.getDelFlag(), row.getDelFlag());
        assertEquals(po.getCreateTime(), row.getCreateTime());
        assertEquals(po.getUpdateTime(), row.getUpdateTime());
    }

    @Test
    @DisplayName("listByInstId：单参原样转交 selectByInstId，逐行 23 字段全量转换")
    void listByInstId委托与转换() {
        TempSignUserPO po = fullPo();
        when(mapper.selectByInstId("inst-9")).thenReturn(List.of(po));
        List<TempSignUser> rows = adapter.listByInstId("inst-9");
        verify(mapper).selectByInstId("inst-9");
        assertEquals(1, rows.size());
        assertAllFields(po, rows.get(0));
    }

    @Test
    @DisplayName("listByInstId：Mapper 返回 null 原样返回 null，不做兜底替换")
    void listByInstId_null原样() {
        when(mapper.selectByInstId("inst-x")).thenReturn(null);
        assertNull(adapter.listByInstId("inst-x"));
    }

    @Test
    @DisplayName("listPendingByUserId：单参原样转交 selectPendingByUserId，逐行 23 字段全量转换")
    void listPendingByUserId委托与转换() {
        TempSignUserPO po = fullPo();
        when(mapper.selectPendingByUserId("u9")).thenReturn(List.of(po));
        List<TempSignUser> rows = adapter.listPendingByUserId("u9");
        verify(mapper).selectPendingByUserId("u9");
        assertEquals(1, rows.size());
        assertAllFields(po, rows.get(0));
    }

    @Test
    @DisplayName("listPendingByUserId：Mapper 返回 null 原样返回 null，不做兜底替换")
    void listPendingByUserId_null原样() {
        when(mapper.selectPendingByUserId("u-x")).thenReturn(null);
        assertNull(adapter.listPendingByUserId("u-x"));
    }
}