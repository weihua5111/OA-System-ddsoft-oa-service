package org.flowengine.reservation.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.domain.enums.DataScopeEnum;
import org.flowengine.reservation.domain.valueobject.DataScopeFilter;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.flowengine.reservation.infrastructure.support.OrderDataScopeSupport;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 数据权限解析器（应用层）。
 * 20261007-chenweihua：把「当前登录人 + 服务配置的数据权限模式」翻译成可下推到 SQL 的过滤条件。
 *
 * <p><b>为什么由服务配置决定而不是由角色决定</b>：功能方案 §6.2 把数据权限做成服务级配置，
 * 因为「谁能看这单」本质上是业务口径——会议室预约全公司可见，
 * 心理咨询只看本人与咨询师，用角色去配会产生几十条难维护的角色规则。
 *
 * <p><b>取不到登录人时的口径</b>：一律按最严的 SERVICE 且 userId 为空处理，
 * 结果是查不到任何数据而不是查到全部——免登链路与定时任务不应该走本方法，
 * 一旦误用，宁可看到空列表也不要看到越权数据。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationDataScopeResolver {

    private final OrderDataScopeSupport dataScopeSupport;

    /**
     * 按服务配置解析过滤条件。
     *
     * @param profile 服务可约档案，可为空（为空按最严处理）
     * @return 数据权限过滤条件
     */
    public DataScopeFilter resolve(ServiceBookingProfile profile) {
        DataScopeEnum scope = profile == null ? DataScopeEnum.SERVICE : profile.getDataScope();
        Long userId = currentUserId();
        Long deptId = currentDeptId();
        return switch (scope) {
            case ALL -> DataScopeFilter.all();
            case DEPT -> DataScopeFilter.builder()
                .scope(DataScopeEnum.DEPT)
                .deptIds(resolveDeptIds(deptId))
                .userId(userId)
                .build();
            case SERVICE -> DataScopeFilter.builder()
                .scope(DataScopeEnum.SERVICE)
                .userId(userId)
                .serviceIds(List.of())
                .build();
        };
    }

    /**
     * 管理端台账用的默认过滤：不限定服务配置，按当前人所在部门可见。
     * 20261007-chenweihua：台账页要跨服务展示，没法逐单去取服务配置，
     * 所以用「本部门及下级」作为默认口径——它比 ALL 安全，又比 SERVICE 实用。
     *
     * @return 数据权限过滤条件
     */
    public DataScopeFilter resolveForAdminList() {
        Long deptId = currentDeptId();
        if (deptId == null) {
            // 无部门归属的管理员（如系统管理员）按 SERVICE 处理会查不到任何单，
            // 这与「系统管理员看不了任何台账」的预期不符，故退化为 ALL
            return DataScopeFilter.all();
        }
        return DataScopeFilter.builder()
            .scope(DataScopeEnum.DEPT)
            .deptIds(resolveDeptIds(deptId))
            .userId(currentUserId())
            .build();
    }

    /** 只按当前人可见（我的预约/我的待办） */
    public DataScopeFilter resolveForSelf() {
        return DataScopeFilter.builder()
            .scope(DataScopeEnum.SERVICE)
            .userId(currentUserId())
            .serviceIds(List.of())
            .build();
    }

    private List<Long> resolveDeptIds(Long deptId) {
        return dataScopeSupport.resolveDeptIds(deptId);
    }

    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }
}
