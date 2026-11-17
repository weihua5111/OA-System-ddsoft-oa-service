package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.support.HrJsonTestSupport;
import org.flowengine.hr.application.payroll.service.impl.HrSalaryItemApplicationServiceImpl;
import org.flowengine.hr.application.payroll.service.impl.HrSalaryStructureApplicationServiceImpl;
import org.flowengine.hr.application.payroll.service.impl.HrSocialSchemeApplicationServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.repository.HrSalaryItemRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileVersionRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua B2-T5：引用禁删守卫下沉单测（T4 Minor-2）。对拍真源页面层文案——
 * salary-structure.vue removeStructure「薪资结构「name」被定薪档案引用（N 人），禁止删除」、
 * removedItemBlocked「薪资项被定薪版本引用，禁止删除」（版本 items 快照 itemId 命中）、
 * social-scheme.vue removeScheme「社保方案「city year」被参保登记引用（N 人），禁止删除」。
 * 钉住：引用命中零删除；无引用放行 deleteByIds。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class PayrollDeleteGuardTest {

    private static final String OPERATOR = "9001";

    @Mock private HrSalaryStructureRepository salaryStructureRepository;
    @Mock private HrSalaryProfileRepository salaryProfileRepository;
    @Mock private HrSalaryItemRepository salaryItemRepository;
    @Mock private HrSalaryProfileVersionRepository salaryProfileVersionRepository;
    @Mock private HrSocialSchemeRepository socialSchemeRepository;
    @Mock private HrSocialEnrollmentRepository socialEnrollmentRepository;

    @InjectMocks private HrSalaryStructureApplicationServiceImpl structureService;
    @InjectMocks private HrSalaryItemApplicationServiceImpl itemService;
    @InjectMocks private HrSocialSchemeApplicationServiceImpl schemeService;

    @BeforeAll
    static void initJson() {
        HrJsonTestSupport.ensureInitialized();
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    @Test
    void 结构删除_被定薪档案引用拒绝_文案照前端() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrSalaryStructure structure = new HrSalaryStructure();
            structure.setId(20L);
            structure.setName("标准薪资结构");
            when(salaryStructureRepository.selectById(20L)).thenReturn(structure);
            when(salaryProfileRepository.selectPage(anyInt(), anyInt(), argThat(c -> c != null && Long.valueOf(20L).equals(c.getStructureId()))))
                    .thenReturn(PageResult.of(List.of(new HrSalaryProfile()), 3, 1, 1));
            assertEquals("薪资结构「标准薪资结构」被定薪档案引用（3 人），禁止删除",
                    assertThrows(ServiceException.class, () -> structureService.remove(List.of(20L))).getMessage());
            verify(salaryStructureRepository, never()).deleteByIds(anyList(), anyString());
        }
    }

    @Test
    void 结构删除_无引用放行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(salaryProfileRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(), 0, 1, 1));
            structureService.remove(List.of(20L));
            verify(salaryStructureRepository).deleteByIds(List.of(20L), OPERATOR);
        }
    }

    @Test
    void 薪资项删除_版本items快照引用拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrSalaryItem item = new HrSalaryItem();
            item.setId(101L);
            item.setStructureId(20L);
            when(salaryItemRepository.selectById(101L)).thenReturn(item);
            HrSalaryProfile profile = new HrSalaryProfile();
            profile.setId(30L);
            profile.setStructureId(20L);
            when(salaryProfileRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(profile), 1, 1, 5000));
            HrSalaryProfileVersion version = new HrSalaryProfileVersion();
            version.setId(40L);
            version.setProfileId(30L);
            // itemId 字符串雪花（落库口径）命中判定
            version.setItems("[{\"itemId\":\"101\",\"amount\":10000}]");
            when(salaryProfileVersionRepository.selectByProfileId(30L)).thenReturn(List.of(version));
            assertEquals("薪资项被定薪版本引用，禁止删除",
                    assertThrows(ServiceException.class, () -> itemService.remove(List.of(101L))).getMessage());
            verify(salaryItemRepository, never()).deleteByIds(anyList(), anyString());
        }
    }

    @Test
    void 薪资项删除_快照未引用放行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrSalaryItem item = new HrSalaryItem();
            item.setId(104L);
            item.setStructureId(20L);
            when(salaryItemRepository.selectById(104L)).thenReturn(item);
            HrSalaryProfile profile = new HrSalaryProfile();
            profile.setId(30L);
            profile.setStructureId(20L);
            when(salaryProfileRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(profile), 1, 1, 5000));
            HrSalaryProfileVersion version = new HrSalaryProfileVersion();
            version.setId(40L);
            version.setProfileId(30L);
            version.setItems("[{\"itemId\":\"101\",\"amount\":10000}]");
            when(salaryProfileVersionRepository.selectByProfileId(30L)).thenReturn(List.of(version));
            itemService.remove(List.of(104L));
            verify(salaryItemRepository).deleteByIds(List.of(104L), OPERATOR);
        }
    }

    @Test
    void 方案删除_被参保登记引用拒绝_文案照前端() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrSocialScheme scheme = new HrSocialScheme();
            scheme.setId(55L);
            scheme.setCity("北京");
            scheme.setYear(2026);
            when(socialSchemeRepository.selectById(55L)).thenReturn(scheme);
            when(socialEnrollmentRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(new HrSocialEnrollment()), 5, 1, 1));
            assertEquals("社保方案「北京 2026」被参保登记引用（5 人），禁止删除",
                    assertThrows(ServiceException.class, () -> schemeService.remove(List.of(55L))).getMessage());
            verify(socialSchemeRepository, never()).deleteByIds(anyList(), anyString());
        }
    }

    @Test
    void 方案删除_无引用放行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(socialEnrollmentRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(), 0, 1, 1));
            schemeService.remove(List.of(55L));
            verify(socialSchemeRepository).deleteByIds(List.of(55L), OPERATOR);
        }
    }
}