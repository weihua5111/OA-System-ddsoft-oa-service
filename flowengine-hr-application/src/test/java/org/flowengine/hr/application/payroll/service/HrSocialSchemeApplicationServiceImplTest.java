package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.payroll.cmd.HrSocialSchemeCmd;
import org.flowengine.hr.application.payroll.service.impl.HrSocialSchemeApplicationServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T6 社保方案服务回归门（T3 审查 Minor-1 六服务零单测闭环）。
 * 钉住：同城市同年度唯一（编辑排除自身；city 精确 equals 防「北京」误匹配「北京市」模糊命中）；
 * 年度 1970~2100 / 比率 0-1 点名 / 基数非负且下限≤上限（schemeError 口径）；
 * 比率 setScale(4, HALF_UP)、基数 round2 落库精度；被参保登记引用禁删（T5 守卫下沉）。
 * 库级兜底：V20261117_10 (city,year) WHERE del_flag='0' 部分唯一索引，服务层查重保留双保险。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSocialSchemeApplicationServiceImplTest {

    private static final Long SCHEME = 91L;
    private static final Long OTHER_SCHEME = 92L;

    @Mock
    private HrSocialSchemeRepository socialSchemeRepository;
    @Mock
    private HrSocialEnrollmentRepository socialEnrollmentRepository;

    @InjectMocks
    private HrSocialSchemeApplicationServiceImpl service;

    /** 全字段合法 Cmd（北京 2026，比率照 seed SS1 演示值） */
    private HrSocialSchemeCmd cmd(String city, Integer year) {
        HrSocialSchemeCmd cmd = new HrSocialSchemeCmd();
        cmd.setCity(city);
        cmd.setYear(year);
        cmd.setPensionUnit(new BigDecimal("0.16"));
        cmd.setPensionPersonal(new BigDecimal("0.08"));
        cmd.setMedicalUnit(new BigDecimal("0.098"));
        cmd.setMedicalPersonal(new BigDecimal("0.02"));
        cmd.setUnemploymentUnit(new BigDecimal("0.005"));
        cmd.setUnemploymentPersonal(new BigDecimal("0.005"));
        cmd.setInjuryUnit(new BigDecimal("0.004"));
        cmd.setMaternityUnit(new BigDecimal("0"));
        cmd.setHousingFundUnit(new BigDecimal("0.12"));
        cmd.setHousingFundPersonal(new BigDecimal("0.12"));
        cmd.setBaseMin(new BigDecimal("6821"));
        cmd.setBaseMax(new BigDecimal("35283"));
        return cmd;
    }

    private HrSocialScheme scheme(Long id, String city, Integer year) {
        HrSocialScheme scheme = new HrSocialScheme();
        scheme.setId(id);
        scheme.setCity(city);
        scheme.setYear(year);
        scheme.setPensionUnit(new BigDecimal("0.1600"));
        scheme.setPensionPersonal(new BigDecimal("0.0800"));
        scheme.setMedicalUnit(new BigDecimal("0.0980"));
        scheme.setMedicalPersonal(new BigDecimal("0.0200"));
        scheme.setUnemploymentUnit(new BigDecimal("0.0050"));
        scheme.setUnemploymentPersonal(new BigDecimal("0.0050"));
        scheme.setInjuryUnit(new BigDecimal("0.0040"));
        scheme.setMaternityUnit(new BigDecimal("0.0000"));
        scheme.setHousingFundUnit(new BigDecimal("0.1200"));
        scheme.setHousingFundPersonal(new BigDecimal("0.1200"));
        scheme.setBaseMin(new BigDecimal("6821.00"));
        scheme.setBaseMax(new BigDecimal("35283.00"));
        scheme.setRevision(1);
        return scheme;
    }

    private void stubSameYear(HrSocialScheme... rows) {
        lenient().when(socialSchemeRepository.selectPage(eq(1), eq(500), any(HrSocialScheme.class)))
                .thenReturn(PageResult.of(List.of(rows), rows.length, 1, 500));
    }

    @Test
    void create_同城同年_拒绝双保险前置查重() {
        stubSameYear(scheme(OTHER_SCHEME, "北京", 2026));
        assertEquals("该城市该年度已有社保方案",
                assertThrows(ServiceException.class, () -> service.create(cmd("北京", 2026))).getMessage());
        verify(socialSchemeRepository, never()).insert(any());
    }

    @Test
    void create_模糊命中异城_精确equals放行_精度落库() {
        // 仓储 city 为模糊匹配：「北京市」行不得误拦「北京」（内存精确比对钉死）
        stubSameYear(scheme(OTHER_SCHEME, "北京市", 2026));
        when(socialSchemeRepository.insert(any())).thenReturn(SCHEME);

        assertEquals(SCHEME, service.create(cmd(" 北京 ", 2026)));

        ArgumentCaptor<HrSocialScheme> ec = ArgumentCaptor.forClass(HrSocialScheme.class);
        verify(socialSchemeRepository).insert(ec.capture());
        assertEquals("北京", ec.getValue().getCity(), "city trim 落库");
        assertEquals(new BigDecimal("0.0800"), ec.getValue().getPensionPersonal(), "比率 setScale(4)（numeric(8,4)）");
        assertEquals(new BigDecimal("0.0050"), ec.getValue().getUnemploymentUnit());
        assertEquals(new BigDecimal("6821.00"), ec.getValue().getBaseMin(), "基数 round2（numeric(12,2)）");
        assertEquals(new BigDecimal("35283.00"), ec.getValue().getBaseMax());
    }

    @Test
    void create_比率越界或缺数_点名拒绝() {
        HrSocialSchemeCmd over = cmd("北京", 2026);
        over.setPensionPersonal(new BigDecimal("1.5"));
        assertEquals("比例「养老个人」须为 0-1 之间的有效数字",
                assertThrows(ServiceException.class, () -> service.create(over)).getMessage());

        HrSocialSchemeCmd missing = cmd("北京", 2026);
        missing.setHousingFundPersonal(null);
        assertEquals("比例「公积金个人」须为 0-1 之间的有效数字",
                assertThrows(ServiceException.class, () -> service.create(missing)).getMessage());
        verify(socialSchemeRepository, never()).insert(any());
    }

    @Test
    void create_年度越界与基数倒挂_拒绝() {
        assertEquals("年度须为有效年份",
                assertThrows(ServiceException.class, () -> service.create(cmd("北京", 1969))).getMessage());
        assertEquals("年度须为有效年份",
                assertThrows(ServiceException.class, () -> service.create(cmd("北京", 2101))).getMessage());
        HrSocialSchemeCmd inverted = cmd("北京", 2026);
        inverted.setBaseMin(new BigDecimal("40000"));
        assertEquals("基数下限不得高于上限",
                assertThrows(ServiceException.class, () -> service.create(inverted)).getMessage());
        verify(socialSchemeRepository, never()).insert(any());
    }

    @Test
    void update_唯一查重排除自身_原城市年度放行() {
        // 删掉排除自身子句（!s.getId().equals(excludeId)）本用例必红：自身行会被误判重复
        when(socialSchemeRepository.selectById(SCHEME)).thenReturn(scheme(SCHEME, "北京", 2026));
        stubSameYear(scheme(SCHEME, "北京", 2026));
        when(socialSchemeRepository.updateById(any())).thenReturn(1);
        HrSocialSchemeCmd cmd = new HrSocialSchemeCmd();
        cmd.setId(SCHEME);
        cmd.setRevision(1);
        cmd.setRemark("年度基数调整");

        service.update(cmd);

        ArgumentCaptor<HrSocialScheme> ec = ArgumentCaptor.forClass(HrSocialScheme.class);
        verify(socialSchemeRepository).updateById(ec.capture());
        assertEquals("北京", ec.getValue().getCity());
        assertEquals(2026, ec.getValue().getYear());
        assertEquals(new BigDecimal("0.0800"), ec.getValue().getPensionPersonal(), "cmd null 比率保留原值");
        assertEquals("年度基数调整", ec.getValue().getRemark());
    }

    @Test
    void update_改年撞他方案_拒绝() {
        when(socialSchemeRepository.selectById(SCHEME)).thenReturn(scheme(SCHEME, "北京", 2025));
        stubSameYear(scheme(OTHER_SCHEME, "北京", 2026));
        HrSocialSchemeCmd cmd = new HrSocialSchemeCmd();
        cmd.setId(SCHEME);
        cmd.setRevision(1);
        cmd.setYear(2026);

        assertEquals("该城市该年度已有社保方案",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        verify(socialSchemeRepository, never()).updateById(any());
    }

    @Test
    void remove_被参保登记引用_禁删() {
        when(socialEnrollmentRepository.selectPage(eq(1), eq(1), any(HrSocialEnrollment.class)))
                .thenReturn(PageResult.of(List.of(), 2L, 1, 1));
        when(socialSchemeRepository.selectById(SCHEME)).thenReturn(scheme(SCHEME, "北京", 2026));

        assertEquals("社保方案「北京 2026」被参保登记引用（2 人），禁止删除",
                assertThrows(ServiceException.class, () -> service.remove(List.of(SCHEME))).getMessage());
        verify(socialSchemeRepository, never()).deleteByIds(anyList(), anyString());
    }
}
