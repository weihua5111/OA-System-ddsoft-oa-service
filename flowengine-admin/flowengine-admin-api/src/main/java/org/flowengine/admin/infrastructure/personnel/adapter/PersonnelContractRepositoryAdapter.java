package org.flowengine.admin.infrastructure.personnel.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.personnel.entity.PersonnelContractPO;
import org.flowengine.admin.domain.model.personnel.repository.PersonnelContractRepository;
import org.flowengine.admin.infrastructure.personnel.mapper.PersonnelContractMapper;
import org.flowengine.admin.web.personnel.dto.ContractQueryDTO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 人事合同仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class PersonnelContractRepositoryAdapter implements PersonnelContractRepository {

    private final PersonnelContractMapper contractMapper;

    @Override
    public Optional<PersonnelContractPO> findById(String id) {
        PersonnelContractPO entity = contractMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<PersonnelContractPO> selectByQuery(ContractQueryDTO query) {
        return contractMapper.selectByQuery(query);
    }

    @Override
    public Long countByQuery(ContractQueryDTO query) {
        return contractMapper.countByQuery(query);
    }

    @Override
    public List<PersonnelContractPO> selectByKeyword(String keyword) {
        return contractMapper.selectByKeyword(keyword);
    }

    @Override
    public List<PersonnelContractPO> selectByDepartmentId(Long departmentId) {
        return contractMapper.selectByDepartmentId(departmentId);
    }

    @Override
    public List<PersonnelContractPO> selectByStatus(String status) {
        return contractMapper.selectByStatus(status);
    }

    @Override
    public List<PersonnelContractPO> selectAll() {
        return contractMapper.selectAll();
    }

    @Override
    public boolean insert(PersonnelContractPO contract) {
        return contractMapper.insert(contract) > 0;
    }

    @Override
    public boolean updateById(PersonnelContractPO contract) {
        return contractMapper.updateById(contract) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return contractMapper.deleteById(id) > 0;
    }

    @Override
    public List<PersonnelContractPO> selectByEmployeeId(String employeeId) {
        return contractMapper.selectByEmployeeId(employeeId);
    }

    @Override
    public String selectMaxContractNo() {
        return contractMapper.selectMaxContractNo();
    }
}
