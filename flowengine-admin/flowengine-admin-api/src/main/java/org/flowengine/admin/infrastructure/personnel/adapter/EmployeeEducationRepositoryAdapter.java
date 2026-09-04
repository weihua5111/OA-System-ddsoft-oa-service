package org.flowengine.admin.infrastructure.personnel.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeEducationPO;
import org.flowengine.admin.domain.model.personnel.repository.EmployeeEducationRepository;
import org.flowengine.admin.infrastructure.personnel.mapper.EmployeeEducationMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 员工学历信息仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class EmployeeEducationRepositoryAdapter implements EmployeeEducationRepository {

    private final EmployeeEducationMapper employeeEducationMapper;

    @Override
    public Optional<EmployeeEducationPO> findById(String id) {
        EmployeeEducationPO entity = employeeEducationMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<EmployeeEducationPO> selectByEmployeeId(String employeeId) {
        return employeeEducationMapper.selectByEmployeeId(employeeId);
    }

    @Override
    public boolean insert(EmployeeEducationPO education) {
        return employeeEducationMapper.insert(education) > 0;
    }

    @Override
    public boolean updateById(EmployeeEducationPO education) {
        return employeeEducationMapper.updateById(education) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return employeeEducationMapper.deleteById(id) > 0;
    }
}
