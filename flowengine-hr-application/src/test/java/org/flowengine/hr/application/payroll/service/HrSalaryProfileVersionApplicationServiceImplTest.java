package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.payroll.query.HrSalaryProfileVersionQuery;
import org.flowengine.hr.application.payroll.service.impl.HrSalaryProfileVersionApplicationServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileVersionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T6 定薪版本服务回归门（T3 审查 Minor-1 六服务零单测闭环）。
 * 钉住：只读契约——接口仅 page/detail 无写方法（版本链由 salaryProfile 定薪/调薪内部 appendVersion 生成，
 * 独立写端点会绕过档案 currentVersionId 推导直改版本链）；profileId/effectDate/sourceDoc 过滤透传；
 * effectDate 经 HrDates 解析（非法格式中文异常）；页参收敛（0/9999→1/500）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSalaryProfileVersionApplicationServiceImplTest {

    private static final Long PROFILE = 100L;
    private static final Long VERSION = 200L;

    @Mock
    private HrSalaryProfileVersionRepository salaryProfileVersionRepository;

    @InjectMocks
    private HrSalaryProfileVersionApplicationServiceImpl service;

    @Test
    void 契约只读_接口仅page与detail_无写方法() {
        Set<String> names = Arrays.stream(HrSalaryProfileVersionApplicationService.class.getMethods())
                .map(java.lang.reflect.Method::getName).collect(Collectors.toSet());
        assertEquals(Set.of("page", "detail"), names,
                "版本链写经档案服务内部生成，本服务加写方法即绕过 currentVersionId 推导（防回归门）");
    }

    @Test
    void page_过滤透传与页参收敛_effectDate解析LocalDate() {
        HrSalaryProfileVersion row = new HrSalaryProfileVersion();
        row.setId(VERSION);
        row.setProfileId(PROFILE);
        when(salaryProfileVersionRepository.selectPage(eq(1), eq(500), any()))
                .thenReturn(PageResult.of(List.of(row), 1L, 1, 500));
        HrSalaryProfileVersionQuery query = new HrSalaryProfileVersionQuery();
        query.setProfileId(PROFILE);
        query.setEffectDate("2026-01-01");
        query.setSourceDoc("入职定薪");

        PageResult<HrSalaryProfileVersion> page = service.page(0, 9999, query);

        assertEquals(1, page.getRows().size());
        assertEquals(VERSION, page.getRows().get(0).getId());
        ArgumentCaptor<HrSalaryProfileVersion> cc = ArgumentCaptor.forClass(HrSalaryProfileVersion.class);
        verify(salaryProfileVersionRepository).selectPage(eq(1), eq(500), cc.capture());
        assertEquals(PROFILE, cc.getValue().getProfileId());
        assertEquals(LocalDate.of(2026, 1, 1), cc.getValue().getEffectDate(), "String 入参经 HrDates 解析");
        assertEquals("入职定薪", cc.getValue().getSourceDoc());
    }

    @Test
    void page_非法生效日_中文业务异常() {
        HrSalaryProfileVersionQuery query = new HrSalaryProfileVersionQuery();
        query.setEffectDate("2026-13-01");
        assertEquals("生效日期格式非法，应为 yyyy-MM-dd：2026-13-01",
                assertThrows(ServiceException.class, () -> service.page(1, 10, query)).getMessage());
    }

    @Test
    void detail_不存在或id空_拒绝() {
        when(salaryProfileVersionRepository.selectById(VERSION)).thenReturn(null);
        assertEquals("定薪版本不存在或已删除",
                assertThrows(ServiceException.class, () -> service.detail(VERSION)).getMessage());
        assertEquals("定薪版本 id 不能为空",
                assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
    }
}
