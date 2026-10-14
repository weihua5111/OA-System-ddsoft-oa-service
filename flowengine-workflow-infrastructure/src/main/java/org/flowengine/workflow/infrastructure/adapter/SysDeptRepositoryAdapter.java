package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.SysDept;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.infrastructure.sys.mapper.SysDeptMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysDeptPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统部门仓储适配器（DDD Infrastructure 层 / 防腐层实现）。
 * <p>
 * 将 {@code SysDeptPO} 转换为领域模型 {@code SysDept}，隔断 application 层对
 * infrastructure 持久化对象的直接依赖。逐字段手写互转，禁反射 / BeanUtils。
 * <p>
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @date 2026-10-14
 */
@Component
@RequiredArgsConstructor
public class SysDeptRepositoryAdapter implements SysDeptRepository {

    private final SysDeptMapper sysDeptMapper;

    @Override
    public List<SysDept> findNormalDepts() {
        return toDomainList(sysDeptMapper.selectNormalDepts());
    }

    @Override
    public List<SysDept> findAllDepts() {
        return toDomainList(sysDeptMapper.selectAllDepts());
    }

    @Override
    public List<SysDept> findChildDeptsByParentId(Long parentId) {
        return toDomainList(sysDeptMapper.selectChildDeptIds(parentId));
    }

    @Override
    public List<SysDept> findChildDeptsByParentIds(List<Long> parentIds) {
        if (parentIds == null || parentIds.isEmpty()) {
            return List.of();
        }
        return toDomainList(sysDeptMapper.selectChildDeptIdsByParentIds(parentIds));
    }

    @Override
    public List<SysDept> findByDeptIds(List<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return List.of();
        }
        return toDomainList(sysDeptMapper.selectByDeptIds(deptIds));
    }

    private List<SysDept> toDomainList(List<SysDeptPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(SysDeptRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static SysDept toDomain(SysDeptPO po) {
        if (po == null) {
            return null;
        }
        return SysDept.builder()
                .deptId(po.getDeptId())
                .parentId(po.getParentId())
                .deptName(po.getDeptName())
                .leader(po.getLeader())
                .deputyLeader(po.getDeputyLeader())
                .clerk(po.getClerk())
                .status(po.getStatus())
                .delFlag(po.getDelFlag())
                .build();
    }
}