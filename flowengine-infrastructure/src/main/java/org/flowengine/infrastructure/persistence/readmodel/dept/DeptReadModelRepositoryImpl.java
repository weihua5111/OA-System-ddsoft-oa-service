package org.flowengine.infrastructure.persistence.readmodel.dept;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.readmodel.dept.DeptQueryCondition;
import org.flowengine.domain.readmodel.dept.DeptReadModel;
import org.flowengine.domain.readmodel.dept.DeptReadModelRepository;
import org.flowengine.infrastructure.persistence.readmodel.mapper.DeptReadModelMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 部门读模型仓储实现
 *
 * @author ChenWeihua
 * @since 2026-04-09
 */
@Slf4j
@Repository("deptReadModelRepository")
@RequiredArgsConstructor
public class DeptReadModelRepositoryImpl implements DeptReadModelRepository {

    private final DeptReadModelMapper baseMapper;

    @Override
    public Optional<DeptReadModel> findById(Long id) {
        return Optional.ofNullable(baseMapper.selectById(id));
    }

    @Override
    public List<DeptReadModel> findList(DeptQueryCondition condition) {
        return baseMapper.selectList(condition);
    }

    @Override
    public List<DeptReadModel> findPage(DeptQueryCondition condition, int pageNum, int pageSize) {
        return baseMapper.selectList(condition);
    }

    @Override
    public long count(DeptQueryCondition condition) {
        return baseMapper.count(condition);
    }

    @Override
    public List<DeptReadModel> findFullTree(Long tenantId) {
        return baseMapper.selectFullTree(tenantId);
    }

    @Override
    public List<DeptReadModel> findLeafDepts(Long tenantId) {
        return baseMapper.selectLeafDepts(tenantId);
    }
}
