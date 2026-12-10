package org.flowengine.reservation.application.support;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.domain.repository.DeptScopeRepository;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.flowengine.reservation.domain.enums.DataScopeEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 预约域数据范围解析测试。
 *
 * <p>本域的口径特殊：范围不是按「操作者角色」而是按**资源自己的发布配置**决定，
 * 所以最危险的两处都在「配置拿不到」的时候——
 * 一旦把缺配置当成「不设限」，台账与列表就会对所有登录人放开全量。
 *
 * <p>这里钉的就是这两条 fail-closed，以及管理端台账在取不到部门时
 * 必须给恒空条件而不是退化成 ALL（源码注释已点名这个风险，测试把它锁住）。
 */
@Tag("dev")
class ReservationDataScopeResolverTest {

    private static final long ME = 4101L;
    private static final long MY_DEPT = 505L;

    @SuppressWarnings("unchecked")
    private ReservationDataScopeResolver resolver(List<Long> deptSubtree) {
        DeptScopeRepository repo = mock(DeptScopeRepository.class);
        when(repo.resolveDeptIds(anyLong())).thenReturn(deptSubtree);
        return new ReservationDataScopeResolver(repo);
    }

    private static MockedStatic<LoginHelper> loginAs(boolean superAdmin, Long deptId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(superAdmin);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(deptId);
        return login;
    }

    /**
     * 档案缺失时必须落到最严的 SERVICE。
     * 若写成 ALL，任何一条没配发布范围的服务记录都会让全员可见。
     */
    @Test
    void 服务档案缺失时按最严口径而不是全量() {
        try (MockedStatic<LoginHelper> login = loginAs(false, MY_DEPT)) {
            var filter = resolver(List.of(MY_DEPT)).resolve(null);
            assertFalse(filter.isAll(), "profile 为空不能退化成全量可见");
            assertEquals(DataScopeEnum.SERVICE, filter.getScope());
        }
    }

    @Test
    void 档案声明ALL才放开全量() {
        ServiceBookingProfile profile = ServiceBookingProfile.builder()
                .dataScope(DataScopeEnum.ALL)
                .build();
        try (MockedStatic<LoginHelper> login = loginAs(false, MY_DEPT)) {
            var filter = resolver(List.of(MY_DEPT)).resolve(profile);
            assertTrue(filter.isAll());
        }
    }

    @Test
    void 档案声明DEPT时展开为本部门及下级() {
        ServiceBookingProfile profile = ServiceBookingProfile.builder()
                .dataScope(DataScopeEnum.DEPT)
                .build();
        try (MockedStatic<LoginHelper> login = loginAs(false, MY_DEPT)) {
            var filter = resolver(List.of(MY_DEPT, 506L, 507L)).resolve(profile);
            assertFalse(filter.isAll());
            assertEquals(List.of(MY_DEPT, 506L, 507L), filter.getDeptIds(),
                    "DEPT 口径要带上下级部门集合，只放本部门会漏掉子部门数据");
        }
    }

    /** 台账跨服务展示，不能逐单取配置，因此默认按部门收敛而不是放开。 */
    @Test
    void 台账默认按部门收敛且非超管不是全量() {
        try (MockedStatic<LoginHelper> login = loginAs(false, MY_DEPT)) {
            var filter = resolver(List.of(MY_DEPT, 506L)).resolveForAdminList();
            assertFalse(filter.isAll());
            assertEquals(List.of(MY_DEPT, 506L), filter.getDeptIds());
        }
    }

    @Test
    void 超管台账才放开全量() {
        try (MockedStatic<LoginHelper> login = loginAs(true, MY_DEPT)) {
            assertTrue(resolver(List.of(MY_DEPT)).resolveForAdminList().isAll());
        }
    }

    /**
     * 取不到部门归属时必须 fail-closed。
     * 退化成 ALL 的话，任何部门字段为空账号（新入职、外部人员）一打开台账就是全公司记录。
     */
    @Test
    void 取不到部门时台账按不可见处理而不是全量() {
        try (MockedStatic<LoginHelper> login = loginAs(false, null)) {
            var filter = resolver(List.of()).resolveForAdminList();
            assertFalse(filter.isAll(), "缺部门归属不能等于看全量");
            assertTrue(filter.getDeptIds().isEmpty(),
                    "应给出恒空条件，由调用方落成永假谓词");
            assertEquals(ME, filter.getUserId());
        }
    }

    /** 「我的预约」只按人收敛，不该顺带放开部门维度。 */
    @Test
    void 个人视角按人收敛且不是全量() {
        try (MockedStatic<LoginHelper> login = loginAs(false, MY_DEPT)) {
            var filter = resolver(List.of(MY_DEPT)).resolveForSelf();
            assertFalse(filter.isAll());
            assertEquals(ME, filter.getUserId());
            assertEquals(DataScopeEnum.SERVICE, filter.getScope());
        }
    }
}
