package org.flowengine.home.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * 分组-用户关联仓储接口（领域层端口）。
 *
 * <p>{@code selectByGroupId} 返回联表 sys_user/sys_dept 的视图结果（同 {@link UserFavoriteRepository} 设计意图）。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
public interface UserGroupUserRepository {

    /** 分页查询分组内的成员视图 */
    List<Map<String, Object>> selectByGroupId(Long groupId, int offset, int limit);

    /** 统计分组有效成员数 */
    int countByGroupId(Long groupId);

    /** 幂等加入分组（已存在则 del_flag 重置） */
    boolean add(Long groupId, String userId, String createBy);

    /** 逻辑移除成员；返回是否成功 */
    boolean remove(Long groupId, String userId);
}
