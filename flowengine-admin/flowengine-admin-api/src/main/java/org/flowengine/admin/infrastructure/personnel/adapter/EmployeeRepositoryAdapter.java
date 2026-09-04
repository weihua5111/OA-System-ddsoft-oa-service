package org.flowengine.admin.infrastructure.personnel.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.personnel.entity.EmployeePO;
import org.flowengine.admin.domain.model.personnel.repository.EmployeeRepository;
import org.flowengine.admin.infrastructure.personnel.mapper.EmployeeMapper;
import org.flowengine.admin.web.personnel.dto.EmployeeQueryDTO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 员工档案仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class EmployeeRepositoryAdapter implements EmployeeRepository {

    private final EmployeeMapper employeeMapper;

    @Override
    public Optional<EmployeePO> findById(String id) {
        EmployeePO entity = employeeMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<EmployeePO> selectByQuery(EmployeeQueryDTO query) {
        return employeeMapper.selectByQuery(query);
    }

    @Override
    public Long countByQuery(EmployeeQueryDTO query) {
        return employeeMapper.countByQuery(query);
    }

    @Override
    public List<EmployeePO> selectByKeyword(String keyword) {
        return employeeMapper.selectByKeyword(keyword);
    }

    @Override
    public List<EmployeePO> selectByDeptId(Long deptId) {
        return employeeMapper.selectByDeptId(deptId);
    }

    @Override
    public List<EmployeePO> selectAll() {
        return employeeMapper.selectAll();
    }

    @Override
    public Long countByStatus(String status) {
        return employeeMapper.countByStatus(status);
    }

    @Override
    public boolean insert(EmployeePO employee) {
        return employeeMapper.insert(employee) > 0;
    }

    @Override
    public boolean updateById(EmployeePO employee) {
        return employeeMapper.updateById(employee) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return employeeMapper.deleteById(id) > 0;
    }
}
