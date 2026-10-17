package org.flowengine.home.infrastructure.home.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.home.domain.model.home.aggregate.UserGroup;
import org.flowengine.home.domain.repository.UserGroupRepository;
import org.flowengine.home.infrastructure.home.entity.FeUserGroupPO;
import org.flowengine.home.infrastructure.home.mapper.FeUserGroupMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户分组仓储实现（基础设施层）。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Repository
@RequiredArgsConstructor
public class UserGroupRepositoryImpl implements UserGroupRepository {

    private final FeUserGroupMapper mapper;

    @Override
    public List<UserGroup> findByUserId(String userId) {
        return mapper.selectByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public UserGroup findById(Long groupId) {
        FeUserGroupPO po = mapper.selectById(groupId);
        return po == null ? null : toDomain(po);
    }

    @Override
    public UserGroup save(UserGroup group) {
        FeUserGroupPO po = toPO(group);
        if (po.getId() == null) {
            mapper.insertGroup(po);
        } else {
            mapper.updateGroup(po);
        }
        return toDomain(po);
    }

    @Override
    public boolean update(UserGroup group, String operator) {
        FeUserGroupPO po = toPO(group);
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        // 20261017-chenweihua-修复审计发现的假防护：updateGroup 的 SQL 带了
        // 「AND user_id = #{userId}」，但 toPO(group) 回填的是**被改那一行自己的 owner**
        // （group 来自 findById(groupId)），等于拿行跟它自己比、恒成立，防护增量为零。
        // 这里把 PO 的 userId 覆盖成调用者：XML 的 SET 子句里没有 user_id 列，
        // 所以这个赋值只影响 WHERE 条件，不会改写数据归属。
        po.setUserId(operator);
        return mapper.updateGroup(po) > 0;
    }

    @Override
    public boolean delete(Long groupId, String userId) {
        return mapper.deleteGroup(groupId, userId) > 0;
    }

    @Override
    public int countByUserId(String userId) {
        return mapper.countByUserId(userId);
    }

    // ============== 领域 ↔ PO 字段拷贝 ==============

    private UserGroup toDomain(FeUserGroupPO po) {
        return UserGroup.builder()
            .id(po.getId())
            .userId(po.getUserId())
            .groupName(po.getGroupName())
            .parentId(po.getParentId())
            .sortOrder(po.getSortOrder())
            .createBy(po.getCreateBy())
            .createTime(po.getCreateTime())
            .updateBy(po.getUpdateBy())
            .updateTime(po.getUpdateTime())
            .delFlag(po.getDelFlag())
            .tenantCode(po.getTenantCode())
            .build();
    }

    private FeUserGroupPO toPO(UserGroup domain) {
        FeUserGroupPO po = new FeUserGroupPO();
        po.setId(domain.getId());
        po.setUserId(domain.getUserId());
        po.setGroupName(domain.getGroupName());
        po.setParentId(domain.getParentId() == null ? "0" : domain.getParentId());
        po.setSortOrder(domain.getSortOrder());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag() == null ? "0" : domain.getDelFlag());
        po.setTenantCode(domain.getTenantCode());
        return po;
    }
}
