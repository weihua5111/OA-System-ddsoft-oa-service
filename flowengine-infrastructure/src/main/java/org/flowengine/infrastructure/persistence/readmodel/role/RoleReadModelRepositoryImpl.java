package org.flowengine.infrastructure.persistence.readmodel.role;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.readmodel.role.RoleQueryCondition;
import org.flowengine.domain.readmodel.role.RoleReadModel;
import org.flowengine.domain.readmodel.role.RoleReadModelRepository;
import org.flowengine.infrastructure.persistence.readmodel.mapper.RoleReadModelMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 角色读模型仓储实现
 *
 * @author ChenWeihua
 * @since 2026-04-09
 */
@Slf4j
@Repository("roleReadModelRepository")
@RequiredArgsConstructor
public class RoleReadModelRepositoryImpl implements RoleReadModelRepository {

    private final RoleReadModelMapper baseMapper;

    @Override
    public Optional<RoleReadModel> findById(Long id) {
        List<RoleReadModel> results = baseMapper.selectByIds(List.of(id));
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    @Override
    public List<RoleReadModel> findList(RoleQueryCondition condition) {
        return baseMapper.selectList(condition);
    }

    @Override
    public List<RoleReadModel> findPage(RoleQueryCondition condition, int pageNum, int pageSize) {
        return baseMapper.selectList(condition);
    }

    @Override
    public long count(RoleQueryCondition condition) {
        return baseMapper.count(condition);
    }
}
