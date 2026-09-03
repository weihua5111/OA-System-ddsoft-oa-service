package org.flowengine.home.domain.repository;

import org.flowengine.home.domain.model.home.aggregate.UserGroup;

import java.util.List;

/**
 * 用户分组仓储接口（领域层端口）。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
public interface UserGroupRepository {

    /** 按用户 ID 取所有有效分组（sortOrder 升序） */
    List<UserGroup> findByUserId(String userId);

    /** 按主键查分组 */
    UserGroup findById(Long groupId);

    /** 写入；返回持久化后的分组（ID 回填） */
    UserGroup save(UserGroup group);

    /** 按主键更新（限定 userId 防误删） */
    boolean update(UserGroup group, String operator);

    /** 逻辑删除分组；返回是否成功 */
    boolean delete(Long groupId, String userId);

    /** 统计该用户有效分组数 */
    int countByUserId(String userId);
}
