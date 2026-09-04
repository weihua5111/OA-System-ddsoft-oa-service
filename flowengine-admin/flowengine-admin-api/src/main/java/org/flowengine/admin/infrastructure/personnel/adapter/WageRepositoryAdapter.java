package org.flowengine.admin.infrastructure.personnel.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.personnel.entity.WageItemPO;
import org.flowengine.admin.domain.model.personnel.entity.WagePO;
import org.flowengine.admin.domain.model.personnel.repository.WageRepository;
import org.flowengine.admin.infrastructure.personnel.mapper.WageMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 工资单仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class WageRepositoryAdapter implements WageRepository {

    private final WageMapper wageMapper;

    @Override
    public Optional<WagePO> findById(String id) {
        WagePO entity = wageMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<WagePO> selectByStatus(String status) {
        return wageMapper.selectByStatus(status);
    }

    @Override
    public List<WagePO> selectAll() {
        return wageMapper.selectAll();
    }

    @Override
    public List<WageItemPO> selectItemsByWageId(String wageId) {
        return wageMapper.selectItemsByWageId(wageId);
    }

    @Override
    public List<WageItemPO> selectItemsByEmployeeId(String employeeId) {
        return wageMapper.selectItemsByEmployeeId(employeeId);
    }

    @Override
    public Optional<WageItemPO> selectItemById(String id) {
        WageItemPO entity = wageMapper.selectItemById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public boolean insert(WagePO wage) {
        return wageMapper.insert(wage) > 0;
    }

    @Override
    public boolean updateById(WagePO wage) {
        return wageMapper.updateById(wage) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return wageMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteItemsByWageId(String wageId) {
        return wageMapper.deleteItemsByWageId(wageId) > 0;
    }

    @Override
    public boolean insertItem(WageItemPO item) {
        return wageMapper.insertItem(item) > 0;
    }

    @Override
    public boolean updateItemById(WageItemPO item) {
        return wageMapper.updateItemById(item) > 0;
    }
}
