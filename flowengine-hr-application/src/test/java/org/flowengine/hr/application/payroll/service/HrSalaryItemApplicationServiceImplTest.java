package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.payroll.cmd.HrSalaryItemCmd;
import org.flowengine.hr.application.payroll.service.impl.HrSalaryItemApplicationServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T6 薪资项服务回归门（T3 审查 Minor-1 六服务零单测闭环）。
 * 钉住：kind 白名单 earning/deduction（TC-PAY-01）；公式点号变量白名单门（formula.ts unknownFormulaVars
 * 同口径——中文项名/数字系数不进本门，未知变量点名拒绝）；金额非负 round2 HALF_UP 到分；
 * taxable 缺省 true / socialBase 缺省 false；同结构不重名（编辑排除自身）；structureId 归属不可迁移；
 * 被定薪版本 items 快照引用禁删（T5 守卫下沉，按 itemId 解析命中即拒）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSalaryItemApplicationServiceImplTest {

    private static final Long STRUCTURE = 10L;
    private static final Long ITEM = 11L;
    private static final Long OTHER_ITEM = 12L;
    private static final Long PROFILE = 100L;

    @Mock
    private HrSalaryItemRepository salaryItemRepository;
    @Mock
    private HrSalaryStructureRepository salaryStructureRepository;
    @Mock
    private HrSalaryProfileRepository salaryProfileRepository;
    @Mock
    private HrSalaryProfileVersionRepository salaryProfileVersionRepository;

    @InjectMocks
    private HrSalaryItemApplicationServiceImpl service;

    private HrSalaryItemCmd cmd(String name, String kind, String amount) {
        HrSalaryItemCmd cmd = new HrSalaryItemCmd();
        cmd.setStructureId(STRUCTURE);
        cmd.setName(name);
        cmd.setKind(kind);
        cmd.setAmount(amount == null ? null : new BigDecimal(amount));
        return cmd;
    }

    private HrSalaryItem item(Long id, String name) {
        HrSalaryItem item = new HrSalaryItem();
        item.setId(id);
        item.setStructureId(STRUCTURE);
        item.setName(name);
        item.setKind("earning");
        item.setAmount(new BigDecimal("8000.00"));
        item.setTaxable(Boolean.TRUE);
        item.setSocialBase(Boolean.FALSE);
        item.setRevision(2);
        return item;
    }

    private void stubStructureAndItems(HrSalaryItem... items) {
        HrSalaryStructure structure = new HrSalaryStructure();
        structure.setId(STRUCTURE);
        lenient().when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(structure);
        lenient().when(salaryItemRepository.selectByStructureId(STRUCTURE)).thenReturn(List.of(items));
    }

    @Test
    void create_kind非白名单_拒绝_TC_PAY_01() {
        stubStructureAndItems();
        assertEquals("薪资项「奖金」增减类型无效",
                assertThrows(ServiceException.class,
                        () -> service.create(cmd("奖金", "bonus", "100"))).getMessage());
        assertEquals("薪资项「奖金」增减类型无效",
                assertThrows(ServiceException.class,
                        () -> service.create(cmd("奖金", null, "100"))).getMessage());
        verify(salaryItemRepository, never()).insert(any());
    }

    @Test
    void create_合法公式与缺省开关_金额round2落库() {
        stubStructureAndItems();
        when(salaryItemRepository.insert(any())).thenReturn(ITEM);
        HrSalaryItemCmd cmd = cmd("绩效", "earning", "100.005");
        cmd.setFormula("基本工资 + attendance.overtimeHours * 0.5 + sales.revenue * 0.01");

        assertEquals(ITEM, service.create(cmd));

        ArgumentCaptor<HrSalaryItem> ec = ArgumentCaptor.forClass(HrSalaryItem.class);
        verify(salaryItemRepository).insert(ec.capture());
        assertEquals(new BigDecimal("100.01"), ec.getValue().getAmount(), "round2 HALF_UP 到分");
        assertEquals(Boolean.TRUE, ec.getValue().getTaxable(), "taxable 缺省 true（DB DEFAULT）");
        assertEquals(Boolean.FALSE, ec.getValue().getSocialBase(), "socialBase 缺省 false（DB DEFAULT）");
        assertEquals(cmd.getFormula(), ec.getValue().getFormula(), "白名单变量+中文项名+数字系数放行");
    }

    @Test
    void create_未知公式变量_去重点名拒绝() {
        stubStructureAndItems();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(withFormula("base.salary + foo.bar + base.salary")));
        assertTrue(ex.getMessage().startsWith("公式变量不存在：base.salary、foo.bar"),
                "未知变量去重保序点名，实际：" + ex.getMessage());
        verify(salaryItemRepository, never()).insert(any());
    }

    private HrSalaryItemCmd withFormula(String formula) {
        HrSalaryItemCmd cmd = cmd("绩效", "earning", "100");
        cmd.setFormula(formula);
        return cmd;
    }

    @Test
    void create_金额null或负数_拒绝() {
        stubStructureAndItems();
        assertEquals("薪资项「绩效」金额须为非负有效数字",
                assertThrows(ServiceException.class, () -> service.create(cmd("绩效", "earning", null))).getMessage());
        assertEquals("薪资项「绩效」金额须为非负有效数字",
                assertThrows(ServiceException.class, () -> service.create(cmd("绩效", "deduction", "-1"))).getMessage());
        verify(salaryItemRepository, never()).insert(any());
    }

    @Test
    void create_同结构重名_拒绝() {
        stubStructureAndItems(item(OTHER_ITEM, "基本工资"));
        assertEquals("薪资项名称重复：基本工资",
                assertThrows(ServiceException.class,
                        () -> service.create(cmd("基本工资", "earning", "8000"))).getMessage());
        verify(salaryItemRepository, never()).insert(any());
    }

    @Test
    void update_改名排除自身_同名放行() {
        stubStructureAndItems(item(ITEM, "基本工资"), item(OTHER_ITEM, "岗位工资"));
        when(salaryItemRepository.selectById(ITEM)).thenReturn(item(ITEM, "基本工资"));
        when(salaryItemRepository.updateById(any())).thenReturn(1);
        HrSalaryItemCmd cmd = new HrSalaryItemCmd();
        cmd.setId(ITEM);
        cmd.setRevision(2);
        cmd.setName("基本工资");

        service.update(cmd);

        verify(salaryItemRepository).updateById(any());
    }

    @Test
    void update_改名撞他项_拒绝() {
        stubStructureAndItems(item(ITEM, "基本工资"), item(OTHER_ITEM, "岗位工资"));
        when(salaryItemRepository.selectById(ITEM)).thenReturn(item(ITEM, "基本工资"));
        HrSalaryItemCmd cmd = new HrSalaryItemCmd();
        cmd.setId(ITEM);
        cmd.setRevision(2);
        cmd.setName("岗位工资");

        assertEquals("薪资项名称重复：岗位工资",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        verify(salaryItemRepository, never()).updateById(any());
    }

    @Test
    void update_structureId不可迁移() {
        when(salaryItemRepository.selectById(ITEM)).thenReturn(item(ITEM, "基本工资"));
        when(salaryItemRepository.updateById(any())).thenReturn(1);
        HrSalaryItemCmd cmd = new HrSalaryItemCmd();
        cmd.setId(ITEM);
        cmd.setRevision(2);
        cmd.setStructureId(999L);
        cmd.setAmount(new BigDecimal("9000"));

        service.update(cmd);

        ArgumentCaptor<HrSalaryItem> ec = ArgumentCaptor.forClass(HrSalaryItem.class);
        verify(salaryItemRepository).updateById(ec.capture());
        assertEquals(STRUCTURE, ec.getValue().getStructureId(), "归属创建后不可迁移（照 B0 userId 防护）");
        assertEquals(new BigDecimal("9000.00"), ec.getValue().getAmount());
    }

    @Test
    void remove_被定薪版本快照引用_禁删() {
        when(salaryItemRepository.selectById(ITEM)).thenReturn(item(ITEM, "基本工资"));
        HrSalaryProfile profile = new HrSalaryProfile();
        profile.setId(PROFILE);
        profile.setStructureId(STRUCTURE);
        when(salaryProfileRepository.selectPage(eq(1), eq(5000), any(HrSalaryProfile.class)))
                .thenReturn(PageResult.of(List.of(profile), 1L, 1, 5000));
        HrSalaryProfileVersion version = new HrSalaryProfileVersion();
        version.setItems("[{\"itemId\":11,\"amount\":8000}]");
        when(salaryProfileVersionRepository.selectByProfileId(PROFILE)).thenReturn(List.of(version));

        assertEquals("薪资项被定薪版本引用，禁止删除",
                assertThrows(ServiceException.class, () -> service.remove(List.of(ITEM))).getMessage());
        verify(salaryItemRepository, never()).deleteByIds(anyList(), anyString());
    }

    @Test
    void remove_快照引用他项_放行逻辑删() {
        when(salaryItemRepository.selectById(ITEM)).thenReturn(item(ITEM, "基本工资"));
        HrSalaryProfile profile = new HrSalaryProfile();
        profile.setId(PROFILE);
        profile.setStructureId(STRUCTURE);
        when(salaryProfileRepository.selectPage(eq(1), eq(5000), any(HrSalaryProfile.class)))
                .thenReturn(PageResult.of(List.of(profile), 1L, 1, 5000));
        HrSalaryProfileVersion version = new HrSalaryProfileVersion();
        version.setItems("[{\"itemId\":12,\"amount\":2000}]");
        when(salaryProfileVersionRepository.selectByProfileId(PROFILE)).thenReturn(List.of(version));
        when(salaryItemRepository.deleteByIds(List.of(ITEM), "system")).thenReturn(1);

        service.remove(List.of(ITEM));

        verify(salaryItemRepository).deleteByIds(List.of(ITEM), "system");
    }
}
