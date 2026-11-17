package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.impl.FeTenderSupplierServiceImpl;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.query.FeTenderSupplierQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 投标供应商应用服务契约口径测试（契约 06 卷 §6.5.1/§6.5.3）。
 * 20261117-chenweihua：钉住 CRUD 外壳文案、创建审计列与回 id、删除空列表不落库、分页归一。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderSupplierServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FeTenderSupplierRepository supplierRepo = mock(FeTenderSupplierRepository.class);
    private final FeTenderSupplierServiceImpl service = new FeTenderSupplierServiceImpl(supplierRepo);

    @Test
    void 创建修改_外壳文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("供应商数据不能为空",
                    assertThrows(ServiceException.class, () -> service.createSupplier(null)).getMessage());
            assertEquals("供应商数据不能为空",
                    assertThrows(ServiceException.class, () -> service.updateSupplier(null)).getMessage());
            assertEquals("供应商数据不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.updateSupplier(new FeTenderSupplier())).getMessage());
        }
    }

    @Test
    void 创建_审计列与回id() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            when(supplierRepo.insert(any(FeTenderSupplier.class))).thenAnswer(invocation -> {
                FeTenderSupplier entity = invocation.getArgument(0);
                entity.setId(95301L);
                return 1;
            });
            FeTenderSupplier entity = new FeTenderSupplier().setName("华东电气有限公司");
            assertEquals(95301L, service.createSupplier(entity));
            assertEquals("tester", entity.getCreateBy());
        }
    }

    @Test
    void 删除_空列表不落库() {
        service.deleteSupplier(null);
        service.deleteSupplier(List.of());
        verify(supplierRepo, never()).deleteByIds(any());
    }

    @Test
    void 分页_归一与上限() {
        when(supplierRepo.selectPage(anyInt(), anyInt(), any(FeTenderSupplierQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        service.pageSupplier(0, 0, null);
        verify(supplierRepo).selectPage(eq(1), eq(10), any(FeTenderSupplierQuery.class));
        service.pageSupplier(2, 9999, null);
        verify(supplierRepo).selectPage(eq(2), eq(500), any(FeTenderSupplierQuery.class));
    }

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }
}