package org.flowengine.infrastructure.persistence.repository.dept;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.dept.aggregate.Dept;
import org.flowengine.domain.model.dept.value.DeptCategory;
import org.flowengine.domain.model.dept.value.DeptStatus;
import org.flowengine.domain.repository.dept.DeptRepository;
import org.flowengine.system.domain.SysDept;
import org.flowengine.system.mapper.SysDeptMapper;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 部门仓储实现
 * <p>
 * 使用 MyBatis-Plus 实现存储功能，完成 Domain 模型与 DO 的相互转换
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class DeptRepositoryImpl implements DeptRepository {

    private final SysDeptMapper deptMapper;

    @Override
    public Optional<Dept> findById(Long deptId) {
        SysDept sysDept = deptMapper.selectById(deptId);
        return Optional.ofNullable(toDomain(sysDept));
    }

    @Override
    public Dept save(Dept dept) {
        SysDept sysDept = toEntity(dept);
        if (dept.getId() != null) {
            deptMapper.updateById(sysDept);
            log.info("[DeptRepository] update: deptId={}, deptName={}", dept.getId(), dept.getDeptName());
        } else {
            deptMapper.insert(sysDept);
            log.info("[DeptRepository] insert: deptId={}, deptName={}", sysDept.getDeptId(), dept.getDeptName());
        }
        return findById(sysDept.getDeptId()).orElse(dept);
    }

    @Override
    public void deleteById(Long deptId) {
        deptMapper.deleteById(deptId);
        log.info("[DeptRepository] delete: deptId={}", deptId);
    }

    @Override
    public List<Dept> findByParentId(Long parentId) {
        List<SysDept> list = deptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getParentId, parentId)
                .eq(SysDept::getDelFlag, "0")
                .orderByAsc(SysDept::getOrderNum)
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Dept> findByTenantId(String tenantId) {
        List<SysDept> list = deptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getTenantId, tenantId)
                .eq(SysDept::getDelFlag, "0")
                .orderByAsc(SysDept::getOrderNum)
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Dept> findAllEffective() {
        // 20261201-chenweihua：树形组装若逐部门 findByParentId 会形成 N+1，这里一次取回后内存挂树
        List<SysDept> list = deptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getDelFlag, "0")
                .orderByAsc(SysDept::getOrderNum)
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public boolean existsById(Long deptId) {
        return deptMapper.selectById(deptId) != null;
    }

    @Override
    public boolean existsByName(String deptName, String tenantId) {
        return deptMapper.selectCount(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getDeptName, deptName)
                .eq(SysDept::getTenantId, tenantId)
                .eq(SysDept::getDelFlag, "0")
        ) > 0;
    }

    @Override
    public boolean hasChildren(Long deptId) {
        return deptMapper.selectCount(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getParentId, deptId)
                .eq(SysDept::getDelFlag, "0")
        ) > 0;
    }

    @Override
    public boolean isUsedByUsers(Long deptId) {
        // TODO: 需要注入 SysUserMapper 来检查用户关联
        // 暂时返回 false，后续完善
        return false;
    }

    @Override
    public long countAll() {
        return deptMapper.selectCount(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getDelFlag, "0")
        );
    }

    /**
     * Domain -> DO 转换
     */
    private Dept toDomain(SysDept sysDept) {
        if (sysDept == null) return null;
        Dept dept = new Dept();
        dept.setId(sysDept.getDeptId());
        dept.setDeptName(sysDept.getDeptName());
        dept.setTenantId(sysDept.getTenantId());
        dept.setParentId(sysDept.getParentId());
        dept.setAncestors(sysDept.getAncestors());
        dept.setOrderNum(sysDept.getOrderNum());
        // sysDept.leader 是 Long，dept.leader 是 String
        dept.setLeader(sysDept.getLeader() != null ? String.valueOf(sysDept.getLeader()) : null);
        dept.setPhone(sysDept.getPhone());
        dept.setEmail(sysDept.getEmail());
        dept.setStatus(sysDept.getStatus() != null && "0".equals(sysDept.getStatus()) ? DeptStatus.NORMAL : DeptStatus.DISABLED);
        dept.setDeptCategory(sysDept.getDeptCategory() != null ? DeptCategory.fromCode(sysDept.getDeptCategory()) : null);
        dept.setChildIds(new HashSet<>());
        return dept;
    }

    /**
     * DO -> Domain 转换
     */
    private SysDept toEntity(Dept dept) {
        SysDept sysDept = new SysDept();
        if (dept.getId() != null) {
            sysDept.setDeptId(dept.getId());
        }
        sysDept.setDeptName(dept.getDeptName());
        sysDept.setTenantId(dept.getTenantId());
        sysDept.setParentId(dept.getParentId());
        sysDept.setAncestors(dept.getAncestors());
        sysDept.setOrderNum(dept.getOrderNum());
        // dept.leader 是 String，sysDept.leader 是 Long
        if (dept.getLeader() != null) {
            try {
                sysDept.setLeader(Long.parseLong(dept.getLeader()));
            } catch (NumberFormatException e) {
                sysDept.setLeader(null);
            }
        }
        sysDept.setPhone(dept.getPhone());
        sysDept.setEmail(dept.getEmail());
        if (dept.getStatus() != null) {
            sysDept.setStatus(dept.getStatus() == DeptStatus.NORMAL ? "0" : "1");
        }
        if (dept.getDeptCategory() != null) {
            sysDept.setDeptCategory(dept.getDeptCategory().getCode());
        }
        return sysDept;
    }
}
