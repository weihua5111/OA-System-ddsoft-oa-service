package org.flowengine.system.service.impl;

import cn.hutool.extra.spring.SpringUtil;
import io.github.linpeilie.Converter;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysDept;
import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.mapper.SysDeptMapper;
import org.flowengine.system.mapper.SysRoleMapper;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ISysDataScopeService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.GenericApplicationContext;

import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * insertDept 父部门校验契约测试（2026-12-03 安全修复回归）。
 *
 * <p>背景：父部门未找到时原实现执行 baseMapper.selectList(null) 跨租户拉取全库部门，
 * 并把 id/name/tenantId 逐行打到 stdout。修复后改为：仅抛 ServiceException + log.warn。
 * 本测试钉住"不扫描全库"这一契约；若有人把 selectList(null) 加回来，测试立即失败。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class SysDeptServiceImplContractTest {

    private static final long MISSING_PARENT_ID = 987654321L;

    @BeforeAll
    static void initSpringUtil() throws Exception {
        // MapstructUtils 静态块依赖 SpringUtil.getBean(Converter.class)。
        // 用反射把最小 ApplicationContext 注入 SpringUtil 的两个静态字段，
        // 让真实 MapstructUtils 可用（不 mock 该类，避免静态初始化失败）。
        GenericApplicationContext ctx = new GenericApplicationContext();
        Converter converter = mock(Converter.class);
        org.mockito.Mockito.doReturn(new SysDept())
                .when(converter)
                .<SysDeptBo, SysDept>convert(
                        org.mockito.ArgumentMatchers.<SysDeptBo>any(),
                        org.mockito.ArgumentMatchers.<Class<SysDept>>eq(SysDept.class));
        ctx.getBeanFactory().registerSingleton("converter", converter);
        ctx.refresh();

        java.lang.reflect.Field ctxField = SpringUtil.class.getDeclaredField("applicationContext");
        ctxField.setAccessible(true);
        ctxField.set(null, ctx);
        java.lang.reflect.Field bfField = SpringUtil.class.getDeclaredField("beanFactory");
        bfField.setAccessible(true);
        bfField.set(null, ctx.getBeanFactory());
    }

    /** TenantHelper.ignore(Supplier/Runnable) 直接透传执行，避免依赖租户上下文。 */
    private static MockedStatic<TenantHelper> tenantPassthrough() {
        return mockStatic(TenantHelper.class, invocation -> {
            if ("ignore".equals(invocation.getMethod().getName()) && invocation.getArguments().length == 1) {
                Object arg = invocation.getArguments()[0];
                if (arg instanceof Supplier<?> supplier) {
                    return supplier.get();
                }
                if (arg instanceof Runnable runnable) {
                    runnable.run();
                    return null;
                }
            }
            return invocation.callRealMethod();
        });
    }

    private static SysDeptServiceImpl newService(SysDeptMapper deptMapper) {
        return new SysDeptServiceImpl(
                deptMapper,
                mock(SysRoleMapper.class),
                mock(SysUserMapper.class),
                mock(ISysDataScopeService.class));
    }

    @Test
    void parentNotFound_throwsWithoutFullTableScan() {
        SysDeptMapper deptMapper = mock(SysDeptMapper.class);
        SysDeptServiceImpl service = newService(deptMapper);

        SysDeptBo bo = new SysDeptBo();
        bo.setDeptName("测试部门");
        bo.setParentId(MISSING_PARENT_ID);

        try (MockedStatic<TenantHelper> tenant = tenantPassthrough()) {
            when(deptMapper.selectById(MISSING_PARENT_ID)).thenReturn(null);

            ServiceException ex = assertThrows(ServiceException.class, () -> service.insertDept(bo));
            assertTrue(ex.getMessage().contains("上级部门不存在"), ex.getMessage());
            assertTrue(ex.getMessage().contains(String.valueOf(MISSING_PARENT_ID)), ex.getMessage());

            // 核心断言：绝不调用 selectList(null) 全表扫描。
            verify(deptMapper, never()).selectList(null);
        }
    }

    @Test
    void parentFound_validParent_createsWithAncestors() {
        SysDeptMapper deptMapper = mock(SysDeptMapper.class);
        SysDeptServiceImpl service = newService(deptMapper);

        SysDeptBo bo = new SysDeptBo();
        bo.setDeptName("子部门");
        bo.setParentId(100L);

        SysDept parent = new SysDept();
        parent.setDeptId(100L);
        parent.setAncestors("0,100");
        parent.setStatus("0");

        try (MockedStatic<TenantHelper> tenant = tenantPassthrough()) {
            when(deptMapper.selectById(100L)).thenReturn(parent);
            when(deptMapper.insert(org.mockito.ArgumentMatchers.any(SysDept.class))).thenReturn(1);

            int result = service.insertDept(bo);

            assertEquals(1, result);
            verify(deptMapper, never()).selectList(null);
        }
    }
}
