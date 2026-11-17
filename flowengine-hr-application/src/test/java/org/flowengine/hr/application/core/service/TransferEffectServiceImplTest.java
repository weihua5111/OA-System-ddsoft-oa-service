package org.flowengine.hr.application.core.service;

import cn.hutool.core.lang.Dict;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.impl.TransferEffectServiceImpl;
import org.flowengine.hr.application.core.support.HrJsonTestSupport;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeExtensionRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.hr.domain.core.repository.HrTransferRepository;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.ISysUserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 异动生效联动单测（覆盖清单 #7；修复轮 R1 主岗裁决同步）。
 * 钉住：after_data 逐字段「有值且变化才写才留痕」；deptId/postId 转发 updateUser
 * （postIds=新主岗+全部原岗−当前主岗，旧主岗剔除对齐前端 emp.postId=next/otherPostIds 不变）
 * + extension.primary_post_id=新主岗（无扩展行回退建档）；levelId 写 extension；
 * salary>0 且异于最新定薪才写沿革；before_data 以生效时点真实快照重留痕；
 * 快照缺失/非法零写入；幂等；乐观锁冲突文案。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class TransferEffectServiceImplTest {

    private static final Long DOC_ID = 8803L;
    private static final Long USER = 777L;
    private static final String OPERATOR = "9001";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrTransferRepository transferRepository;
    @Mock
    private HrEmployeeProjectionRepository projectionRepository;
    @Mock
    private HrEmployeeExtensionRepository extensionRepository;
    @Mock
    private HrSalaryHistoryRepository salaryHistoryRepository;
    @Mock
    private HrChangeLogService changeLogService;
    @Mock
    private ISysUserService sysUserService;

    @InjectMocks
    private TransferEffectServiceImpl service;

    @BeforeAll
    static void bootstrapJson() {
        HrJsonTestSupport.ensureInitialized();
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrTransfer approvedDoc(String afterJson) {
        HrTransfer doc = new HrTransfer();
        doc.setId(DOC_ID);
        doc.setUserId(USER);
        doc.setApprovalStatus("approved");
        doc.setAfterData(afterJson);
        doc.setEffectDate(LocalDate.of(2026, 5, 1));
        doc.setBeforeData("{\"deptId\":\"100\"}"); // 创建时旧快照，生效时必须重拍
        doc.setRevision(1);
        return doc;
    }

    private HrEmployeeView emp() {
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(USER);
        emp.setNickName("张三");
        emp.setDeptId(200L);
        emp.setPostId(300L);
        emp.setLevelId(11L);
        emp.setEmpStatus("regular");
        emp.setStatus("0");
        return emp;
    }

    private void stubHappyPath(HrTransfer doc) {
        lenient().when(transferRepository.selectById(DOC_ID)).thenReturn(doc);
        lenient().when(projectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp());
        HrSalaryHistory base = new HrSalaryHistory();
        base.setSalary(new BigDecimal("12000"));
        base.setSourceDoc("8801");
        lenient().when(salaryHistoryRepository.selectByUserId(USER)).thenReturn(List.of(base));
        lenient().when(projectionRepository.selectPostIdsByUserId(USER)).thenReturn(List.of(300L, 305L));
        lenient().when(extensionRepository.updateJobLevel(USER, 12L, OPERATOR)).thenReturn(1);
        lenient().when(extensionRepository.updatePrimaryPost(anyLong(), anyLong(), anyString())).thenReturn(1);
        lenient().when(sysUserService.updateUser(any(SysUserBo.class))).thenReturn(1);
        lenient().when(transferRepository.updateById(doc)).thenReturn(1);
    }

    @Test
    void 生效_四字段全变_逐字段留痕_主岗兼岗合并_before重快照() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrTransfer doc = approvedDoc("{\"deptId\":\"201\",\"postId\":\"301\",\"levelId\":\"12\",\"salary\":\"16000\"}");
            stubHappyPath(doc);

            service.effect(DOC_ID);

            // 部门/主岗位转发 updateUser：新主岗 + 原兼岗（旧主岗 300 剔除 —— 新主岗 301 id>旧主岗，
            // min 口径会读侧主岗不变的 Critical 场景，R1 裁决对齐前端）
            ArgumentCaptor<SysUserBo> bo = ArgumentCaptor.forClass(SysUserBo.class);
            verify(sysUserService).updateUser(bo.capture());
            assertEquals(201L, bo.getValue().getDeptId());
            assertArrayEquals(new Long[]{301L, 305L}, bo.getValue().getPostIds(),
                    "postIds = 新主岗 + 全部原岗 − 当前主岗（clear=true 全量重插，旧主岗不保留为兼岗）");

            // 主岗真源写 extension.primary_post_id + 职级 + 调薪
            verify(extensionRepository).updatePrimaryPost(USER, 301L, OPERATOR);
            verify(extensionRepository).updateJobLevel(USER, 12L, OPERATOR);
            ArgumentCaptor<HrSalaryHistory> salary = ArgumentCaptor.forClass(HrSalaryHistory.class);
            verify(salaryHistoryRepository).append(salary.capture());
            assertEquals(new BigDecimal("16000"), salary.getValue().getSalary());
            assertEquals(LocalDate.of(2026, 5, 1), salary.getValue().getEffectDate());

            // 逐字段留痕 4 条，salary 掩码
            ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, times(4)).append(logs.capture());
            List<HrChangeLogCmd> all = logs.getAllValues();
            assertEquals("deptId", all.get(0).getField());
            assertEquals("200", all.get(0).getBefore());
            assertEquals("201", all.get(0).getAfter());
            assertEquals("postId", all.get(1).getField());
            assertEquals("300", all.get(1).getBefore());
            assertEquals("301", all.get(1).getAfter());
            assertEquals("levelId", all.get(2).getField());
            assertEquals("11", all.get(2).getBefore());
            assertEquals("12", all.get(2).getAfter());
            assertEquals("salary", all.get(3).getField());
            assertEquals("****", all.get(3).getBefore());
            assertEquals("****", all.get(3).getAfter());

            // before_data 生效时点真实快照（创建时旧快照被替换）
            Dict before = JsonUtils.parseMap(doc.getBeforeData());
            assertEquals("200", before.getStr("deptId"));
            assertEquals("300", before.getStr("postId"));
            assertEquals("11", before.getStr("levelId"));
            assertEquals(0, new BigDecimal(String.valueOf(before.get("salary")))
                    .compareTo(new BigDecimal("12000")), "salary 前值=最新定薪真源");
            assertEquals("effected", doc.getApprovalStatus());
            assertEquals(OPERATOR, doc.getUpdateBy());
        }
    }

    @Test
    void 生效_快照与现状全同_零联动零留痕_仍回写effected() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrTransfer doc = approvedDoc("{\"deptId\":\"200\",\"postId\":\"300\",\"levelId\":\"11\",\"salary\":\"12000\"}");
            stubHappyPath(doc);

            service.effect(DOC_ID);

            verify(sysUserService, never()).updateUser(any());
            verify(extensionRepository, never()).updateJobLevel(anyLong(), anyLong(), anyString());
            verify(extensionRepository, never()).updatePrimaryPost(anyLong(), anyLong(), anyString());
            verify(salaryHistoryRepository, never()).append(any());
            verifyNoInteractions(changeLogService);
            verify(transferRepository).updateById(doc);
            assertEquals("effected", doc.getApprovalStatus());
        }
    }

    @Test
    void 生效_仅部门异动_不携带岗位_只留一条痕() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrTransfer doc = approvedDoc("{\"deptId\":\"201\"}");
            stubHappyPath(doc);

            service.effect(DOC_ID);

            ArgumentCaptor<SysUserBo> bo = ArgumentCaptor.forClass(SysUserBo.class);
            verify(sysUserService).updateUser(bo.capture());
            assertEquals(201L, bo.getValue().getDeptId());
            assertNull(bo.getValue().getPostIds(), "岗位未异动不得携带 postIds（防误清兼岗）");
            verify(extensionRepository, never()).updatePrimaryPost(anyLong(), anyLong(), anyString());
            ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, times(1)).append(logs.capture());
            assertEquals("deptId", logs.getValue().getField());
        }
    }

    @Test
    void 生效_兼岗晋升主岗_旧主岗剔除() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrTransfer doc = approvedDoc("{\"postId\":\"305\"}");
            stubHappyPath(doc);

            service.effect(DOC_ID);

            ArgumentCaptor<SysUserBo> bo = ArgumentCaptor.forClass(SysUserBo.class);
            verify(sysUserService).updateUser(bo.capture());
            assertArrayEquals(new Long[]{305L}, bo.getValue().getPostIds(),
                    "原兼岗 305 晋升主岗，旧主岗 300 剔除（前端 otherPostIds 不变口径），LinkedHashSet 去重");
            assertNull(bo.getValue().getDeptId(), "部门未异动不携带");
            verify(extensionRepository).updatePrimaryPost(USER, 305L, OPERATOR);
        }
    }

    @Test
    void 生效_主岗写入无扩展行_回退建档携带新主岗() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrTransfer doc = approvedDoc("{\"postId\":\"301\"}");
            stubHappyPath(doc);
            when(extensionRepository.updatePrimaryPost(USER, 301L, OPERATOR)).thenReturn(0);

            service.effect(DOC_ID);

            verify(extensionRepository).insertHireInfo(USER, null, null, null, 301L, OPERATOR);
        }
    }

    @Test
    void 生效_薪资与最新定薪相同_不写沿革不留痕() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrTransfer doc = approvedDoc("{\"deptId\":\"201\",\"salary\":\"12000\"}");
            stubHappyPath(doc);

            service.effect(DOC_ID);

            verify(salaryHistoryRepository, never()).append(any());
            ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, times(1)).append(logs.capture());
            assertEquals("deptId", logs.getValue().getField());
        }
    }

    @Test
    void 快照缺失或非法_零写入拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrTransfer blank = approvedDoc("  ");
            when(transferRepository.selectById(DOC_ID)).thenReturn(blank);
            when(projectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp());
            assertEquals("异动单缺少异动后快照，无法生效",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            HrTransfer array = approvedDoc("[1,2]");
            when(transferRepository.selectById(DOC_ID)).thenReturn(array);
            assertEquals("异动后快照格式非法，应为 JSON 对象",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            HrTransfer broken = approvedDoc("not json");
            when(transferRepository.selectById(DOC_ID)).thenReturn(broken);
            assertEquals("异动后快照格式非法，应为 JSON 对象",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            HrTransfer badId = approvedDoc("{\"deptId\":\"abc\"}");
            when(transferRepository.selectById(DOC_ID)).thenReturn(badId);
            assertEquals("异动后快照 deptId 格式非法：abc",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            verify(sysUserService, never()).updateUser(any());
            verifyNoInteractions(changeLogService);
            verify(transferRepository, never()).updateById(any());
        }
    }

    @Test
    void 幂等_已effected二次生效_零写入() {
        HrTransfer doc = approvedDoc("{\"deptId\":\"201\"}");
        doc.setApprovalStatus("effected");
        when(transferRepository.selectById(DOC_ID)).thenReturn(doc);

        service.effect(DOC_ID);

        verify(transferRepository, never()).updateById(any());
        verifyNoInteractions(projectionRepository, extensionRepository, salaryHistoryRepository,
                changeLogService, sysUserService);
    }

    @Test
    void 状态门_非approved_拒绝() {
        HrTransfer doc = approvedDoc("{\"deptId\":\"201\"}");
        doc.setApprovalStatus("draft");
        when(transferRepository.selectById(DOC_ID)).thenReturn(doc);
        assertEquals("仅已审批通过的异动单可生效",
                assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        verifyNoInteractions(sysUserService, changeLogService);
    }

    @Test
    void 回写0行_冲突文案() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrTransfer doc = approvedDoc("{\"deptId\":\"201\"}");
            stubHappyPath(doc);
            when(transferRepository.updateById(doc)).thenReturn(0);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        }
    }
}