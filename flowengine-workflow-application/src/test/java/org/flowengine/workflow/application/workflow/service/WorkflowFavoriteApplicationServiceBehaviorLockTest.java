package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.FavoriteProcessDTO;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link WorkflowFavoriteApplicationService} 行为锁定测试（AD-002 第十一批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿（2cd2beb11），端口化后仅把 mock 边界换成
 * InstFavoriteRepository/InstInfoRepository 端口，断言逐字不动：
 * favorite 的「先查实例后查收藏」校验顺序与异常文案（「流程实例不存在: {instId}」）、
 * 重复收藏幂等跳过、落库字段集（userId/instId/createTime，id 留空）、
 * cancelFavorite 参数顺序与影响行数透传、isFavorite 的 >0 语义（端口侧收敛为 boolean）、
 * getFavoriteCount 透传、getFavoriteList 的 offset=(pageNum-1)*pageSize 分页口径、空 ids 短路、
 * 按收藏顺序回填与缺失跳过、keyword 对 name/sn 的 contains 过滤（null/空白不过滤）、
 * 500 条分批口径、VO 全字段映射（含 updateTime/startime/num 等）。
 * SQL 形状本身由适配器契约测试钉死。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("WorkflowFavoriteApplicationService 行为锁定")
@Tag("dev")
class WorkflowFavoriteApplicationServiceBehaviorLockTest {

    private static final String USER_ID = "1001";
    private static final String INST_ID = "inst-001";
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 11, 30, 0);

    @Mock
    private InstFavoriteRepository instFavoriteRepository;
    @Mock
    private InstInfoRepository instInfoRepository;

    @InjectMocks
    private WorkflowFavoriteApplicationService service;

    private static InstInfo info(String instId, String name, String sn) {
        InstInfo info = new InstInfo();
        info.setInstId(instId);
        info.setName(name);
        info.setSn(sn);
        return info;
    }

    private static FavoriteProcessDTO dto(String instId) {
        FavoriteProcessDTO dto = new FavoriteProcessDTO();
        dto.setInstId(instId);
        return dto;
    }

    @Test
    @DisplayName("favorite：实例不存在抛「流程实例不存在: {instId}」，不落收藏")
    void favorite实例不存在抛异常文案逐字() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.favorite(dto(INST_ID), USER_ID))
                .hasMessage("流程实例不存在: " + INST_ID);
        verify(instFavoriteRepository, never()).save(any(InstFavorite.class));
    }

    @Test
    @DisplayName("favorite：先查实例后查收藏，顺序不可颠倒")
    void favorite校验顺序先实例后收藏() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(info(INST_ID, "请假", "SN-1")));
        when(instFavoriteRepository.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(false);

        service.favorite(dto(INST_ID), USER_ID);

        InOrder order = inOrder(instInfoRepository, instFavoriteRepository);
        order.verify(instInfoRepository).findByInstId(INST_ID);
        order.verify(instFavoriteRepository).existsByUserAndInst(USER_ID, INST_ID);
        order.verify(instFavoriteRepository).save(any(InstFavorite.class));
    }

    @Test
    @DisplayName("favorite：已收藏幂等跳过，不重复插入")
    void favorite已收藏幂等跳过() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(info(INST_ID, "请假", "SN-1")));
        when(instFavoriteRepository.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(true);

        service.favorite(dto(INST_ID), USER_ID);

        verify(instFavoriteRepository, never()).save(any(InstFavorite.class));
    }

    @Test
    @DisplayName("favorite：落库字段集 userId/instId/createTime，id 留空由存储端生成")
    void favorite落库字段集() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(info(INST_ID, "请假", "SN-1")));
        when(instFavoriteRepository.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(false);

        service.favorite(dto(INST_ID), USER_ID);

        ArgumentCaptor<InstFavorite> captor = ArgumentCaptor.forClass(InstFavorite.class);
        verify(instFavoriteRepository).save(captor.capture());
        InstFavorite saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getInstId()).isEqualTo(INST_ID);
        assertThat(saved.getCreateTime()).isNotNull();
        assertThat(saved.getId()).isNull();
    }

    @Test
    @DisplayName("cancelFavorite：userId/instId 按原顺序透传删除")
    void cancelFavorite参数顺序透传() {
        when(instFavoriteRepository.deleteByUserAndInst(USER_ID, INST_ID)).thenReturn(3);

        service.cancelFavorite(INST_ID, USER_ID);

        verify(instFavoriteRepository).deleteByUserAndInst(USER_ID, INST_ID);
    }

    @Test
    @DisplayName("isFavorite：计数 >0 为 true，0 为 false")
    void isFavorite大于零语义() {
        when(instFavoriteRepository.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(false);
        assertThat(service.isFavorite(USER_ID, INST_ID)).isFalse();

        when(instFavoriteRepository.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(true);
        assertThat(service.isFavorite(USER_ID, INST_ID)).isTrue();
    }

    @Test
    @DisplayName("getFavoriteCount：countByUser 原样透传")
    void getFavoriteCount透传() {
        when(instFavoriteRepository.countByUser(USER_ID)).thenReturn(7);
        assertThat(service.getFavoriteCount(USER_ID)).isEqualTo(7);
    }

    @Test
    @DisplayName("getFavoriteList：offset=(pageNum-1)*pageSize，limit=pageSize")
    void getFavoriteList分页口径() {
        when(instFavoriteRepository.selectInstIdsByUser(USER_ID, 10, 20)).thenReturn(List.of());

        service.getFavoriteList(USER_ID, null, 3, 10);

        verify(instFavoriteRepository).selectInstIdsByUser(USER_ID, 10, 20);
    }

    @Test
    @DisplayName("getFavoriteList：ids 为 null 或空直接返回空列表，不下发批量查询")
    void getFavoriteList空ids短路() {
        when(instFavoriteRepository.selectInstIdsByUser(eq(USER_ID), anyInt(), anyInt())).thenReturn(null);
        assertThat(service.getFavoriteList(USER_ID, null, 1, 20)).isEmpty();

        when(instFavoriteRepository.selectInstIdsByUser(eq(USER_ID), anyInt(), anyInt())).thenReturn(List.of());
        assertThat(service.getFavoriteList(USER_ID, null, 1, 20)).isEmpty();

        verify(instInfoRepository, never()).findByInstIds(anyList());
    }

    @Test
    @DisplayName("getFavoriteList：IN 查询乱序返回仍按收藏顺序回填，缺失实例跳过")
    void getFavoriteList按收藏顺序回填跳过缺失() {
        when(instFavoriteRepository.selectInstIdsByUser(USER_ID, 20, 0))
                .thenReturn(List.of("b", "a", "c"));
        when(instInfoRepository.findByInstIds(anyList()))
                .thenReturn(List.of(info("a", "甲", "SN-A"), info("b", "乙", "SN-B")));

        List<InstInfoVO> result = service.getFavoriteList(USER_ID, null, 1, 20);

        assertThat(result).extracting(InstInfoVO::getInstId).containsExactly("b", "a");
    }

    @Test
    @DisplayName("getFavoriteList：keyword 命中 name 或 sn 才保留，null/空白不过滤")
    void getFavoriteList关键词过滤口径() {
        when(instFavoriteRepository.selectInstIdsByUser(USER_ID, 20, 0))
                .thenReturn(List.of("a", "b", "c"));
        InstInfo a = info("a", "请假申请", "SN-A");
        InstInfo b = info("b", "报销", "SN-请假-B");
        InstInfo c = info("c", null, null);
        when(instInfoRepository.findByInstIds(anyList())).thenReturn(List.of(a, b, c));

        assertThat(service.getFavoriteList(USER_ID, "请假", 1, 20))
                .extracting(InstInfoVO::getInstId).containsExactly("a", "b");
        assertThat(service.getFavoriteList(USER_ID, null, 1, 20))
                .extracting(InstInfoVO::getInstId).containsExactly("a", "b", "c");
        assertThat(service.getFavoriteList(USER_ID, "  ", 1, 20))
                .extracting(InstInfoVO::getInstId).containsExactly("a", "b", "c");
        assertThat(service.getFavoriteList(USER_ID, "不存在", 1, 20)).isEmpty();
    }

    @Test
    @DisplayName("getFavoriteList：超过 500 条按 500 分批查询")
    void getFavoriteList分批口径() {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 501; i++) {
            ids.add("inst-" + i);
        }
        when(instFavoriteRepository.selectInstIdsByUser(USER_ID, 600, 0)).thenReturn(ids);
        when(instInfoRepository.findByInstIds(anyList())).thenReturn(List.of());

        service.getFavoriteList(USER_ID, null, 1, 600);

        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(instInfoRepository, times(2)).findByInstIds(captor.capture());
        assertThat(captor.getAllValues().get(0)).hasSize(500);
        assertThat(captor.getAllValues().get(1)).hasSize(1);
    }

    @Test
    @DisplayName("getFavoriteList：VO 全字段映射，updateTime/startime/num 不丢")
    void getFavoriteListVO字段集完整() {
        InstInfo po = info(INST_ID, "请假申请", "SN-001");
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
        when(instFavoriteRepository.selectInstIdsByUser(USER_ID, 20, 0)).thenReturn(List.of(INST_ID));
        when(instInfoRepository.findByInstIds(anyList())).thenReturn(List.of(po));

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