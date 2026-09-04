package org.flowengine.admin.infrastructure.personnel.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeWorkPO;
import org.flowengine.admin.domain.model.personnel.repository.EmployeeWorkRepository;
import org.flowengine.admin.infrastructure.personnel.mapper.EmployeeWorkMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 员工工作经历仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class EmployeeWorkRepositoryAdapter implements EmployeeWorkRepository {

    private final EmployeeWorkMapper employeeWorkMapper;

    @Override
    public Optional<EmployeeWorkPO> findById(String id) {
        EmployeeWorkPO entity = employeeWorkMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<EmployeeWorkPO> selectWorkByEmployeeId(String employeeId) {
        return employeeWorkMapper.selectWorkByEmployeeId(employeeId);
    }

    @Override
    public boolean insert(EmployeeWorkPO work) {
        return employeeWorkMapper.insert(work) > 0;
    }

    @Override
    public boolean updateById(EmployeeWorkPO work) {
        return employeeWorkMapper.updateById(work) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return employeeWorkMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteWorkByEmployeeId(String employeeId) {
        return employeeWorkMapper.deleteWorkByEmployeeId(employeeId) > 0;
    }
}
