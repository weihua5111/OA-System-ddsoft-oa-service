package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.payroll.cmd.HrSalaryProfileCmd;
import org.flowengine.hr.application.payroll.service.impl.HrSalaryProfileApplicationServiceImpl;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
import org.flowengine.hr.domain.payroll.repository.HrSalaryItemRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileVersionRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T3 定薪档案服务单测（版本链核心）。
 * 钉住：一人一档查重（「该员工已有定薪档案，请走调薪」）；仅在职可定薪；定薪生首版并回填 currentVersionId；
 * 调薪生新版本旧版不删；currentVersionId 推导（≤今天最新、全未来回落原当前版，resolveCurrentVersionId 口径）；
 * userId/structureId 不可迁移；revision 冲突文案；金额行非负与结构归属门。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSalaryProfileApplicationServiceImplTest {

    private static final Long USER = 1L;
    private static final Long STRUCTURE = 10L;
    private static final Long ITEM = 11L;
    private static final Long PROFILE = 100L;
    private static final Long VERSION = 200L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrSalaryProfileRepository salaryProfileRepository;
    @Mock
    private HrSalaryProfileVersionRepository salaryProfileVersionRepository;
    @Mock
    private HrSalaryStructureRepository salaryStructureRepository;
    @Mock
    private HrSalaryItemRepository salaryItemRepository;
    @Mock
    private HrEmployeeProjectionRepository employeeProjectionRepository;

    @InjectMocks
    private HrSalaryProfileApplicationServiceImpl service;

    private HrEmployeeView activeEmployee() {
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(USER);
        emp.setEmpStatus("regular");
        return emp;
    }

    private HrSalaryProfileCmd cmd(String effectDate, String amount) {
        HrSalaryProfileCmd cmd = new HrSalaryProfileCmd();
        cmd.setUserId(USER);
        cmd.setStructureId(STRUCTURE);
        cmd.setEffectDate(effectDate);
        cmd.setSourceDoc("入职定薪");
        HrSalaryProfileCmd.ItemAmount row = new HrSalaryProfileCmd.ItemAmount();
        row.setItemId(ITEM);
        row.setAmount(amount == null ? null : new BigDecimal(amount));
        cmd.setItems(List.of(row));
        return cmd;
    }

    private void stubCreateDeps() {
        lenient().when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(activeEmployee());
        HrSalaryStructure structure = new HrSalaryStructure();
        structure.setId(STRUCTURE);
        lenient().when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(structure);
        lenient().when(salaryProfileRepository.selectByUserId(USER)).thenReturn(null);
        HrSalaryItem item = new HrSalaryItem();
        item.setId(ITEM);
        item.setName("基本工资");
        lenient().when(salaryItemRepository.selectByStructureId(STRUCTURE)).thenReturn(List.of(item));
    }

    private HrSalaryProfile existProfile() {
        HrSalaryProfile exist = new HrSalaryProfile();
        exist.setId(PROFILE);
        exist.setUserId(USER);
        exist.setStructureId(STRUCTURE);
        exist.setCurrentVersionId(VERSION);
        exist.setRevision(3);
        return exist;
    }

    private HrSalaryProfileVersion version(Long id, LocalDate effectDate) {
        HrSalaryProfileVersion v = new HrSalaryProfileVersion();
        v.setId(id);
        v.setProfileId(PROFILE);
        v.setEffectDate(effectDate);
        return v;
    }

    @Test
    void 定薪_已有档案_拒绝重复定薪() {
        stubCreateDeps();
        when(salaryProfileRepository.selectByUserId(USER)).thenReturn(existProfile());
        assertEquals("该员工已有定薪档案，请走调薪",
                assertThrows(ServiceException.class, () -> service.create(cmd("2026-01-01", "8000"))).getMessage());
    }

    @Test
    void 定薪_离职员工_拒绝() {
        HrEmployeeView left = activeEmployee();
        left.setEmpStatus("left");
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(left);
        assertEquals("仅在职员工可定薪",
                assertThrows(ServiceException.class, () -> service.create(cmd("2026-01-01", "8000"))).getMessage());
    }

    @Test
    void 定薪_负数金额_拒绝() {
        stubCreateDeps();
        assertEquals("薪资项「基本工资」金额须为非负有效数字",
                assertThrows(ServiceException.class, () -> service.create(cmd("2026-01-01", "-1"))).getMessage());
    }

    @Test
    void 定薪_项不属于结构_拒绝防悬空引用() {
        stubCreateDeps();
        when(salaryItemRepository.selectByStructureId(STRUCTURE)).thenReturn(List.of());
        assertEquals("薪资项不属于该薪资结构",
                assertThrows(ServiceException.class, () -> service.create(cmd("2026-01-01", "8000"))).getMessage());
    }

    @Test
    void 定薪_生首版_回填currentVersionId_items快照itemId字符串() {
        stubCreateDeps();
        when(salaryProfileRepository.insert(any())).thenReturn(PROFILE);
        when(salaryProfileVersionRepository.insert(any())).thenReturn(VERSION);
        when(salaryProfileRepository.updateById(any())).thenReturn(1);

        Long id = service.create(cmd("2026-01-01", "8000"));

        assertEquals(PROFILE, id);
        ArgumentCaptor<HrSalaryProfileVersion> vc = ArgumentCaptor.forClass(HrSalaryProfileVersion.class);
        verify(salaryProfileVersionRepository).insert(vc.capture());
        assertEquals(PROFILE, vc.getValue().getProfileId());
        assertEquals(LocalDate.of(2026, 1, 1), vc.getValue().getEffectDate());
        // itemId 雪花字符串入 JSON（契约 itemId:string，防前端精度丢失）；金额 round2 到分
        assertTrue(vc.getValue().getItems().contains("\"itemId\":\"11\""), vc.getValue().getItems());
        assertTrue(vc.getValue().getItems().contains("8000.00"), vc.getValue().getItems());
        ArgumentCaptor<HrSalaryProfile> pc = ArgumentCaptor.forClass(HrSalaryProfile.class);
        verify(salaryProfileRepository).updateById(pc.capture());
        assertEquals(VERSION, pc.getValue().getCurrentVersionId());
    }

    @Test
    void 调薪_未来生效版本_保持原当前版不生效() {
        HrSalaryProfileCmd cmd = cmd(LocalDate.now().plusYears(1).toString(), "9000");
        cmd.setId(PROFILE);
        cmd.setRevision(3);
        when(salaryProfileRepository.selectById(PROFILE)).thenReturn(existProfile());
        when(salaryItemRepository.selectByStructureId(STRUCTURE)).thenReturn(List.of(item()));
        when(salaryProfileVersionRepository.insert(any())).thenReturn(300L);
        // 新版本全在未来（effect_date 倒序首行即最新）
        when(salaryProfileVersionRepository.selectByProfileId(PROFILE))
                .thenReturn(List.of(version(300L, LocalDate.now().plusYears(1))));
        when(salaryProfileRepository.updateById(any())).thenReturn(1);

        service.update(cmd);

        ArgumentCaptor<HrSalaryProfile> pc = ArgumentCaptor.forClass(HrSalaryProfile.class);
        verify(salaryProfileRepository).updateById(pc.capture());
        assertEquals(VERSION, pc.getValue().getCurrentVersionId(), "全未来回落原当前版");
        assertEquals(USER, pc.getValue().getUserId(), "userId 不可迁移");
        assertEquals(STRUCTURE, pc.getValue().getStructureId(), "structureId 不可迁移");
    }

    @Test
    void 调薪_已生效新版本_取最新当前版_旧版不删() {
        HrSalaryProfileCmd cmd = cmd(LocalDate.now().toString(), "9000");
        cmd.setId(PROFILE);
        cmd.setRevision(3);
        cmd.setUserId(999L);
        cmd.setStructureId(999L);
        when(salaryProfileRepository.selectById(PROFILE)).thenReturn(existProfile());
        when(salaryItemRepository.selectByStructureId(STRUCTURE)).thenReturn(List.of(item()));
        when(salaryProfileVersionRepository.insert(any())).thenReturn(300L);
        when(salaryProfileVersionRepository.selectByProfileId(PROFILE))
                .thenReturn(List.of(version(300L, LocalDate.now()), version(VERSION, LocalDate.now().minusMonths(1))));
        when(salaryProfileRepository.updateById(any())).thenReturn(1);

        service.update(cmd);

        ArgumentCaptor<HrSalaryProfile> pc = ArgumentCaptor.forClass(HrSalaryProfile.class);
        verify(salaryProfileRepository).updateById(pc.capture());
        assertEquals(300L, pc.getValue().getCurrentVersionId());
        assertEquals(USER, pc.getValue().getUserId(), "残留模型 userId 不信任");
        assertEquals(STRUCTURE, pc.getValue().getStructureId(), "残留模型 structureId 不信任");
        // 旧版本不删：仅 insert 新版本，无 deleteByIds 调用
        verify(salaryProfileVersionRepository, org.mockito.Mockito.never()).deleteByIds(any(), any());
    }

    @Test
    void 调薪_revision冲突_中文文案() {
        HrSalaryProfileCmd cmd = cmd("2026-01-01", "9000");
        cmd.setId(PROFILE);
        cmd.setRevision(3);
        when(salaryProfileRepository.selectById(PROFILE)).thenReturn(existProfile());
        when(salaryItemRepository.selectByStructureId(STRUCTURE)).thenReturn(List.of(item()));
        when(salaryProfileVersionRepository.insert(any())).thenReturn(300L);
        when(salaryProfileVersionRepository.selectByProfileId(PROFILE))
                .thenReturn(List.of(version(300L, LocalDate.of(2026, 1, 1))));
        when(salaryProfileRepository.updateById(any())).thenReturn(0);

        assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void 调薪_cmd无revision_回退先读值更新成功() {
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段——回退先读值作乐观锁基数，不再前置拒绝
        HrSalaryProfileCmd cmd = cmd("2026-01-01", "9000");
        cmd.setId(PROFILE);
        when(salaryProfileRepository.selectById(PROFILE)).thenReturn(existProfile());
        when(salaryItemRepository.selectByStructureId(STRUCTURE)).thenReturn(List.of(item()));
        when(salaryProfileVersionRepository.insert(any())).thenReturn(300L);
        when(salaryProfileVersionRepository.selectByProfileId(PROFILE))
                .thenReturn(List.of(version(300L, LocalDate.of(2026, 1, 1))));
        when(salaryProfileRepository.updateById(any())).thenReturn(1);

        service.update(cmd);

        ArgumentCaptor<HrSalaryProfile> pc = ArgumentCaptor.forClass(HrSalaryProfile.class);
        verify(salaryProfileRepository).updateById(pc.capture());
        assertEquals(3, pc.getValue().getRevision(), "cmd 无 revision 用先读值作乐观锁基数");
    }

    private HrSalaryItem item() {
        HrSalaryItem item = new HrSalaryItem();
        item.setId(ITEM);
        item.setName("基本工资");
        return item;
    }
}
