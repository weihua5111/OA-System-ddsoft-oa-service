package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstFavoritePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstFavoriteApplicationService} 行为锁定测试（AD-002 第十一批端口化先行）。
 *
 * <p>端口化前锁住现状：validateFavoriteArgs 的校验顺序与异常文案
 * （先「用户ID不能为空」后「流程实例ID不能为空」）、favorite 的实例存在性校验文案
 * （「流程实例不存在: {procInstId}」）、重复收藏幂等成功、落库字段集、
 * cancelFavorite/isFavorite 的校验前置、getFavoriteCount 的 userId 校验与 int→long 透传、
 * getFavoriteList 的 userId 校验、safePageNum=max(pageNum,1)、safePageSize=pageSize<=0?20:pageSize、
 * offset 口径、空 ids 短路、按收藏顺序回填与缺失跳过、keyword 过滤的 null 名称/流水号兜底空串语义、
 * VO 全字段映射（含 updateTime）。端口化只允许替换注入类型与查询边界，断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("InstFavoriteApplicationService 行为锁定")
@Tag("dev")
class InstFavoriteApplicationServiceBehaviorLockTest {

    private static final String USER_ID = "1001";
    private static final String INST_ID = "inst-001";
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 11, 30, 0);

    @Mock
    private InstFavoriteMapper instFavoriteMapper;
    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstFavoriteApplicationService service;

    private static InstInfoPO po(String instId, String name, String sn) {
        InstInfoPO po = new InstInfoPO();
        po.setInstId(instId);
        po.setName(name);
        po.setSn(sn);
        return po;
    }

    @Test
    @DisplayName("favorite：userId 为 null/空白先抛「用户ID不能为空」，不触库")
    void favorite用户ID校验优先() {
        assertThatThrownBy(() -> service.favorite(null, INST_ID))
                .hasMessage("用户ID不能为空");
        assertThatThrownBy(() -> service.favorite("  ", INST_ID))
                .hasMessage("用户ID不能为空");
        verifyNoInteractions(instFavoriteMapper, instInfoMapper);
    }

    @Test
    @DisplayName("favorite：procInstId 为 null/空白次抛「流程实例ID不能为空」")
    void favorite实例ID校验次之() {
        assertThatThrownBy(() -> service.favorite(USER_ID, null))
                .hasMessage("流程实例ID不能为空");
        assertThatThrownBy(() -> service.favorite(USER_ID, " "))
                .hasMessage("流程实例ID不能为空");
        verifyNoInteractions(instFavoriteMapper, instInfoMapper);
    }

    @Test
    @DisplayName("favorite：实例不存在抛「流程实例不存在: {procInstId}」，不落收藏")
    void favorite实例不存在抛异常文案逐字() {
        when(instInfoMapper.selectByInstId(INST_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.favorite(USER_ID, INST_ID))
                .hasMessage("流程实例不存在: " + INST_ID);
        verify(instFavoriteMapper, never()).insert(any(InstFavoritePO.class));
    }

    @Test
    @DisplayName("favorite：先查实例后查收藏，顺序不可颠倒")
    void favorite校验顺序先实例后收藏() {
        when(instInfoMapper.selectByInstId(INST_ID)).thenReturn(po(INST_ID, "请假", "SN-1"));
        when(instFavoriteMapper.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(0);

        service.favorite(USER_ID, INST_ID);

        InOrder order = inOrder(instInfoMapper, instFavoriteMapper);
        order.verify(instInfoMapper).selectByInstId(INST_ID);
        order.verify(instFavoriteMapper).existsByUserAndInst(USER_ID, INST_ID);
        order.verify(instFavoriteMapper).insert(any(InstFavoritePO.class));
    }

    @Test
    @DisplayName("favorite：已收藏幂等成功，不重复插入")
    void favorite已收藏幂等成功() {
        when(instInfoMapper.selectByInstId(INST_ID)).thenReturn(po(INST_ID, "请假", "SN-1"));
        when(instFavoriteMapper.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(1);

        service.favorite(USER_ID, INST_ID);

        verify(instFavoriteMapper, never()).insert(any(InstFavoritePO.class));
    }

    @Test
    @DisplayName("favorite：落库字段集 userId/instId/createTime，id 留空由存储端生成")
    void favorite落库字段集() {
        when(instInfoMapper.selectByInstId(INST_ID)).thenReturn(po(INST_ID, "请假", "SN-1"));
        when(instFavoriteMapper.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(0);

        service.favorite(USER_ID, INST_ID);

        ArgumentCaptor<InstFavoritePO> captor = ArgumentCaptor.forClass(InstFavoritePO.class);
        verify(instFavoriteMapper).insert(captor.capture());
        InstFavoritePO saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getInstId()).isEqualTo(INST_ID);
        assertThat(saved.getCreateTime()).isNotNull();
        assertThat(saved.getId()).isNull();
    }

    @Test
    @DisplayName("cancelFavorite：校验前置，userId/procInstId 按原顺序透传删除")
    void cancelFavorite校验与参数顺序() {
        assertThatThrownBy(() -> service.cancelFavorite(null, INST_ID))
                .hasMessage("用户ID不能为空");
        assertThatThrownBy(() -> service.cancelFavorite(USER_ID, null))
                .hasMessage("流程实例ID不能为空");
        verifyNoInteractions(instFavoriteMapper);

        service.cancelFavorite(USER_ID, INST_ID);
        verify(instFavoriteMapper).deleteByUserAndInst(USER_ID, INST_ID);
    }

    @Test
    @DisplayName("isFavorite：校验前置，计数 >0 为 true，0 为 false")
    void isFavorite校验与大于零语义() {
        assertThatThrownBy(() -> service.isFavorite(null, INST_ID))
                .hasMessage("用户ID不能为空");
        assertThatThrownBy(() -> service.isFavorite(USER_ID, ""))
                .hasMessage("流程实例ID不能为空");

        when(instFavoriteMapper.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(0);
        assertThat(service.isFavorite(USER_ID, INST_ID)).isFalse();

        when(instFavoriteMapper.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(3);
        assertThat(service.isFavorite(USER_ID, INST_ID)).isTrue();
    }

    @Test
    @DisplayName("getFavoriteCount：userId 空抛「用户ID不能为空」，计数 int→long 透传")
    void getFavoriteCount校验与透传() {
        assertThatThrownBy(() -> service.getFavoriteCount(null))
                .hasMessage("用户ID不能为空");
        assertThatThrownBy(() -> service.getFavoriteCount(" "))
                .hasMessage("用户ID不能为空");

        when(instFavoriteMapper.countByUser(USER_ID)).thenReturn(7);
        assertThat(service.getFavoriteCount(USER_ID)).isEqualTo(7L);
    }

    @Test
    @DisplayName("getFavoriteList：userId 空抛「用户ID不能为空」，不触库")
    void getFavoriteList用户校验() {
        assertThatThrownBy(() -> service.getFavoriteList(null, null, 1, 20))
                .hasMessage("用户ID不能为空");
        assertThatThrownBy(() -> service.getFavoriteList(" ", null, 1, 20))
                .hasMessage("用户ID不能为空");
        verifyNoInteractions(instFavoriteMapper, instInfoMapper);
    }

    @Test
    @DisplayName("getFavoriteList：safePageNum=max(pageNum,1)，safePageSize=pageSize<=0?20:pageSize")
    void getFavoriteList分页归一口径() {
        when(instFavoriteMapper.selectInstIdsByUser(eq(USER_ID), anyInt(), anyInt())).thenReturn(List.of());

        service.getFavoriteList(USER_ID, null, 0, 0);
        verify(instFavoriteMapper).selectInstIdsByUser(USER_ID, 20, 0);

        service.getFavoriteList(USER_ID, null, -5, -1);
        verify(instFavoriteMapper, org.mockito.Mockito.times(2)).selectInstIdsByUser(USER_ID, 20, 0);

        service.getFavoriteList(USER_ID, null, 3, 10);
        verify(instFavoriteMapper).selectInstIdsByUser(USER_ID, 10, 20);
    }

    @Test
    @DisplayName("getFavoriteList：ids 为 null 或空直接返回空列表，不下发批量查询")
    void getFavoriteList空ids短路() {
        when(instFavoriteMapper.selectInstIdsByUser(eq(USER_ID), anyInt(), anyInt())).thenReturn(null);
        assertThat(service.getFavoriteList(USER_ID, null, 1, 20)).isEmpty();

        when(instFavoriteMapper.selectInstIdsByUser(eq(USER_ID), anyInt(), anyInt())).thenReturn(List.of());
        assertThat(service.getFavoriteList(USER_ID, null, 1, 20)).isEmpty();

        verify(instInfoMapper, never()).selectByInstIds(anyList());
    }

    @Test
    @DisplayName("getFavoriteList：IN 查询乱序返回仍按收藏顺序回填，缺失实例跳过")
    void getFavoriteList按收藏顺序回填跳过缺失() {
        when(instFavoriteMapper.selectInstIdsByUser(USER_ID, 20, 0))
                .thenReturn(List.of("b", "a", "c"));
        when(instInfoMapper.selectByInstIds(anyList()))
                .thenReturn(List.of(po("a", "甲", "SN-A"), po("b", "乙", "SN-B")));

        List<InstInfoVO> result = service.getFavoriteList(USER_ID, null, 1, 20);

        assertThat(result).extracting(InstInfoVO::getInstId).containsExactly("b", "a");
    }

    @Test
    @DisplayName("getFavoriteList：keyword 过滤 null 名称/流水号兜底空串，null/空白关键词不过滤")
    void getFavoriteList关键词null兜底语义() {
        when(instFavoriteMapper.selectInstIdsByUser(USER_ID, 20, 0))
                .thenReturn(List.of("a", "b", "c"));
        InstInfoPO a = po("a", "请假申请", "SN-A");
        InstInfoPO b = po("b", null, "SN-请假-B");
        InstInfoPO c = po("c", null, null);
        when(instInfoMapper.selectByInstIds(anyList())).thenReturn(List.of(a, b, c));

        assertThat(service.getFavoriteList(USER_ID, "请假", 1, 20))
                .extracting(InstInfoVO::getInstId).containsExactly("a", "b");
        assertThat(service.getFavoriteList(USER_ID, null, 1, 20))
                .extracting(InstInfoVO::getInstId).containsExactly("a", "b", "c");
        assertThat(service.getFavoriteList(USER_ID, "  ", 1, 20))
                .extracting(InstInfoVO::getInstId).containsExactly("a", "b", "c");
        assertThat(service.getFavoriteList(USER_ID, "不存在", 1, 20)).isEmpty();
    }

    @Test
    @DisplayName("getFavoriteList：VO 全字段映射，updateTime/startime/num 不丢")
    void getFavoriteListVO字段集完整() {
        InstInfoPO po = po(INST_ID, "请假申请", "SN-001");
        po.setId(9L);
        po.setStartime(T1);
        po.setStarter("1001");
        po.setUrgency("urgent");
        po.setNum("N-1");
        po.setWorkNameExpression("expr");
        po.setStepFormInfo("{}");
        po.setProcessName("请假流程");
        po.setStatus(1);
        po.setHoldUpStatus(0);
        po.setTimeOutStatus(0);
        po.setDeleteStatus(0);
        po.setExcelTotalAddress("total.xlsx");
        po.setExcelMonthAddress("month.xlsx");
        po.setProcId("pid-1");
        po.setProcKey("pkey");
        po.setModelid("m-1");
        po.setCurrentStepId("s-1");
        po.setCurrentStepName("部门审批");
        po.setTaskid("task-1");
        po.setStepid("step-1");
        po.setBusinessKey("bk-1");
        po.setBusinessType("bt-1");
        po.setFormId("f-1");
        po.setFrmVer("2");
        po.setTenantId(100L);
        po.setCreateTime(T1);
        po.setUpdateTime(T2);
        po.setDelFlag(0);
        when(instFavoriteMapper.selectInstIdsByUser(USER_ID, 20, 0)).thenReturn(List.of(INST_ID));
        when(instInfoMapper.selectByInstIds(anyList())).thenReturn(List.of(po));

        InstInfoVO vo = service.getFavoriteList(USER_ID, null, 1, 20).get(0);

        assertThat(vo.getId()).isEqualTo(9L);
        assertThat(vo.getInstId()).isEqualTo(INST_ID);
        assertThat(vo.getName()).isEqualTo("请假申请");
        assertThat(vo.getSn()).isEqualTo("SN-001");
        assertThat(vo.getStartime()).isEqualTo(T1);
        assertThat(vo.getStarter()).isEqualTo("1001");
        assertThat(vo.getUrgency()).isEqualTo("urgent");
        assertThat(vo.getNum()).isEqualTo("N-1");
        assertThat(vo.getWorkNameExpression()).isEqualTo("expr");
        assertThat(vo.getStepFormInfo()).isEqualTo("{}");
        assertThat(vo.getProcessName()).isEqualTo("请假流程");
        assertThat(vo.getStatus()).isEqualTo(1);
        assertThat(vo.getHoldUpStatus()).isEqualTo(0);
        assertThat(vo.getTimeOutStatus()).isEqualTo(0);
        assertThat(vo.getDeleteStatus()).isEqualTo(0);
        assertThat(vo.getExcelTotalAddress()).isEqualTo("total.xlsx");
        assertThat(vo.getExcelMonthAddress()).isEqualTo("month.xlsx");
        assertThat(vo.getProcId()).isEqualTo("pid-1");
        assertThat(vo.getProcKey()).isEqualTo("pkey");
        assertThat(vo.getModelid()).isEqualTo("m-1");
        assertThat(vo.getCurrentStepId()).isEqualTo("s-1");
        assertThat(vo.getCurrentStepName()).isEqualTo("部门审批");
        assertThat(vo.getTaskid()).isEqualTo("task-1");
        assertThat(vo.getStepid()).isEqualTo("step-1");
        assertThat(vo.getBusinessKey()).isEqualTo("bk-1");
        assertThat(vo.getBusinessType()).isEqualTo("bt-1");
        assertThat(vo.getFormId()).isEqualTo("f-1");
        assertThat(vo.getFrmVer()).isEqualTo("2");
        assertThat(vo.getTenantId()).isEqualTo(100L);
        assertThat(vo.getCreateTime()).isEqualTo(T1);
        assertThat(vo.getUpdateTime()).isEqualTo(T2);
        assertThat(vo.getDelFlag()).isEqualTo(0);
        // 旧 PO→VO 映射显式 ignore 的四个字段保持 null
        assertThat(vo.getUserId()).isNull();
        assertThat(vo.getUserName()).isNull();
        assertThat(vo.getDeptName()).isNull();
        assertThat(vo.getCurhandler()).isNull();
    }
}