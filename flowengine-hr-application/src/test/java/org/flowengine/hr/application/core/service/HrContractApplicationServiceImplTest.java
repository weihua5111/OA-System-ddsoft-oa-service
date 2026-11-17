package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrContractCmd;
import org.flowengine.hr.application.core.service.impl.HrContractApplicationServiceImpl;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 合同校验单测（覆盖清单 #4 + #10）。
 * 钉住：签署≤起始≤到期（等值边界放行）；非法日期中文拒绝；contractStatus 五值白名单外拒绝；
 * create 服务端定 draft/active 缺省；update 先读后改不碰 userId/审批字段、合并后再验日期序；
 * updateById=0 冲突文案。selectExpiring 区间口径见 HrContractRepositoryImplTest（真跑 wrapper）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrContractApplicationServiceImplTest {

    private static final Long USER = 777L;
    private static final String OPERATOR = "9001";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrContractRepository contractRepository;

    @InjectMocks
    private HrContractApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrContractCmd cmd() {
        HrContractCmd cmd = new HrContractCmd();
        cmd.setUserId(USER);
        cmd.setType("劳动合同");
        cmd.setSignDate("2026-03-01");
        cmd.setStartDate("2026-03-15");
        cmd.setEndDate("2029-03-14");
        cmd.setSignTimes(1);
        return cmd;
    }

    private HrContract exist() {
        HrContract entity = new HrContract();
        entity.setId(55L);
        entity.setUserId(USER);
        entity.setType("劳动合同");
        entity.setSignDate(LocalDate.of(2026, 3, 1));
        entity.setStartDate(LocalDate.of(2026, 3, 15));
        entity.setEndDate(LocalDate.of(2029, 3, 14));
        entity.setContractStatus("active");
        entity.setApprovalStatus("effected");
        entity.setApprovedBy("原审批人");
        entity.setRevision(4);
        return entity;
    }

    @Test
    void 新建_合法日期序_缺省active与draft_审计落库() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(contractRepository.insert(any(HrContract.class))).thenReturn(55L);

            assertEquals(55L, service.create(cmd()));

            ArgumentCaptor<HrContract> saved = ArgumentCaptor.forClass(HrContract.class);
            verify(contractRepository).insert(saved.capture());
            assertEquals(LocalDate.of(2026, 3, 1), saved.getValue().getSignDate());
            assertEquals(LocalDate.of(2026, 3, 15), saved.getValue().getStartDate());
            assertEquals(LocalDate.of(2029, 3, 14), saved.getValue().getEndDate());
            assertEquals("active", saved.getValue().getContractStatus(), "未传状态缺省 active");
            assertEquals("draft", saved.getValue().getApprovalStatus(), "单据状态服务端定 draft");
            assertEquals(OPERATOR, saved.getValue().getCreateBy());
            assertEquals(0, saved.getValue().getRevision());
        }
    }

    @Test
    void 新建_同日边界_签署等于起始等于到期_放行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(contractRepository.insert(any(HrContract.class))).thenReturn(56L);
            HrContractCmd cmd = cmd();
            cmd.setSignDate("2026-03-15");
            cmd.setStartDate("2026-03-15");
            cmd.setEndDate("2026-03-15");
            assertEquals(56L, service.create(cmd), "≤ 是闭边界，等值必须放行");
        }
    }

    @Test
    void 新建_签署晚于起始或起始晚于到期_拒绝零写入() {
        HrContractCmd signLate = cmd();
        signLate.setSignDate("2026-03-16");
        assertEquals("签署日期不能晚于合同起始日期",
                assertThrows(ServiceException.class, () -> service.create(signLate)).getMessage());

        HrContractCmd startLate = cmd();
        startLate.setEndDate("2026-03-14");
        assertEquals("合同起始日期不能晚于到期日期",
                assertThrows(ServiceException.class, () -> service.create(startLate)).getMessage());
        verify(contractRepository, never()).insert(any());
    }

    @Test
    void 新建_非法日期格式_中文拒绝() {
        HrContractCmd bad = cmd();
        bad.setSignDate("2026/03/01");
        assertEquals("签署日期格式非法，应为 yyyy-MM-dd：2026/03/01",
                assertThrows(ServiceException.class, () -> service.create(bad)).getMessage());
        verify(contractRepository, never()).insert(any());
    }

    @Test
    void 新建_五值白名单逐一放行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(contractRepository.insert(any(HrContract.class))).thenReturn(57L);
            for (String status : new String[]{"active", "expiring", "expired", "terminated", "renewed"}) {
                HrContractCmd cmd = cmd();
                cmd.setContractStatus(status);
                assertEquals(57L, service.create(cmd), "白名单值应放行：" + status);
            }
            verify(contractRepository, org.mockito.Mockito.times(5)).insert(any());
        }
    }

    @Test
    void 新建_白名单外状态_拒绝零写入() {
        HrContractCmd bad = cmd();
        bad.setContractStatus("void");
        assertEquals("合同状态非法，应为 active/expiring/expired/terminated/renewed",
                assertThrows(ServiceException.class, () -> service.create(bad)).getMessage());
        verify(contractRepository, never()).insert(any());
    }

    @Test
    void 修改_先读后改_不碰userId与审批字段_合并后验日期序() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrContract exist = exist();
            when(contractRepository.selectById(55L)).thenReturn(exist);
            when(contractRepository.updateById(exist)).thenReturn(1);

            HrContractCmd cmd = new HrContractCmd();
            cmd.setId(55L);
            cmd.setRevision(4);
            cmd.setUserId(999L); // 归属不可迁移
            cmd.setRemark("续签备注");
            service.update(cmd);

            ArgumentCaptor<HrContract> saved = ArgumentCaptor.forClass(HrContract.class);
            verify(contractRepository).updateById(saved.capture());
            assertEquals(USER, saved.getValue().getUserId(), "userId 归属不可迁移");
            assertEquals("effected", saved.getValue().getApprovalStatus(), "审批字段通用 update 不覆盖");
            assertEquals("原审批人", saved.getValue().getApprovedBy());
            assertEquals(LocalDate.of(2029, 3, 14), saved.getValue().getEndDate(), "未携带日期保持原值");
            assertEquals("续签备注", saved.getValue().getRemark());
            assertEquals(4, saved.getValue().getRevision());
            assertEquals(OPERATOR, saved.getValue().getUpdateBy());
        }
    }

    @Test
    void 修改_合并后日期序非法_拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrContract exist = exist();
            when(contractRepository.selectById(55L)).thenReturn(exist);

            HrContractCmd cmd = new HrContractCmd();
            cmd.setId(55L);
            cmd.setRevision(4);
            cmd.setEndDate("2026-03-14"); // 早于库中起始 2026-03-15
            assertEquals("合同起始日期不能晚于到期日期",
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
            verify(contractRepository, never()).updateById(any());
        }
    }

    @Test
    void 修改_写回0行_冲突文案() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrContract exist = exist();
            when(contractRepository.selectById(55L)).thenReturn(exist);
            when(contractRepository.updateById(exist)).thenReturn(0);

            HrContractCmd cmd = new HrContractCmd();
            cmd.setId(55L);
            cmd.setRevision(4);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        }
    }
}