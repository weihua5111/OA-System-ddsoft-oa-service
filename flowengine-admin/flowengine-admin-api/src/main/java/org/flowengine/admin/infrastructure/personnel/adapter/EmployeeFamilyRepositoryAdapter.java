package org.flowengine.admin.infrastructure.personnel.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeFamilyPO;
import org.flowengine.admin.domain.model.personnel.repository.EmployeeFamilyRepository;
import org.flowengine.admin.infrastructure.personnel.mapper.EmployeeFamilyMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 员工家庭成员仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class EmployeeFamilyRepositoryAdapter implements EmployeeFamilyRepository {

    private final EmployeeFamilyMapper employeeFamilyMapper;

    @Override
    public Optional<EmployeeFamilyPO> findById(String id) {
        EmployeeFamilyPO entity = employeeFamilyMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<EmployeeFamilyPO> selectFamilyByEmployeeId(String employeeId) {
        return employeeFamilyMapper.selectFamilyByEmployeeId(employeeId);
    }

    @Override
    public boolean insert(EmployeeFamilyPO family) {
        return employeeFamilyMapper.insert(family) > 0;
    }

    @Override
    public boolean updateById(EmployeeFamilyPO family) {
        return employeeFamilyMapper.updateById(family) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return employeeFamilyMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteFamilyByEmployeeId(String employeeId) {
        return employeeFamilyMapper.deleteFamilyByEmployeeId(employeeId) > 0;
    }
}
