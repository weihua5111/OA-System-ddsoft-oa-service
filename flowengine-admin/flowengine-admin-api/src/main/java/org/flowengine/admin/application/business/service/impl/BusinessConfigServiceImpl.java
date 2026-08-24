package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.BusinessConfigService;
import org.flowengine.admin.domain.model.business.entity.BusinessConfig;
import org.flowengine.admin.infrastructure.business.mapper.BusinessConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 业务配置服务实现（工资/合同/人事/实习）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessConfigServiceImpl implements BusinessConfigService {

    private final BusinessConfigMapper businessConfigMapper;

    @Override
    public List<BusinessConfig> list() {
        return businessConfigMapper.selectList(null);
    }

    @Override
    public List<BusinessConfig> listByType(String configType) {
        return businessConfigMapper.selectByConfigType(configType);
    }

    @Override
    public List<BusinessConfig> listByYearMonth(String configType, String year, String month) {
        return businessConfigMapper.selectByYearMonth(configType, year, month);
    }

    @Override
    public List<BusinessConfig> listPublished() {
        return businessConfigMapper.selectPublished();
    }

    @Override
    public BusinessConfig getById(Long id) {
        return businessConfigMapper.selectById(id);
    }

    @Override
    public List<BusinessConfig> listByPersonnelName(String personnelName) {
        return businessConfigMapper.selectByPersonnelName(personnelName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(BusinessConfig entity) {
        // 如果是工资类型，自动计算实发工资
        if (BusinessConfig.CONFIG_TYPE_WAGE.equals(entity.getConfigType())) {
            entity.calculateTotalSalary();
        }

        if (entity.getId() != null) {
            log.info("更新业务配置, id={}, configType={}", entity.getId(), entity.getConfigType());
            return businessConfigMapper.updateById(entity) > 0;
        } else {
            log.info("新增业务配置, configType={}, name={}", entity.getConfigType(), entity.getConfigName());
            return businessConfigMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveBatch(List<BusinessConfig> entities) {
        if (entities == null || entities.isEmpty()) {
            return false;
        }

        for (BusinessConfig entity : entities) {
            if (BusinessConfig.CONFIG_TYPE_WAGE.equals(entity.getConfigType())) {
                entity.calculateTotalSalary();
            }
        }

        log.info("批量保存业务配置, count={}", entities.size());
        return saveBatch(entities);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        log.info("删除业务配置, id={}", id);
        return businessConfigMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        log.info("批量删除业务配置, ids={}", ids);
        return businessConfigMapper.deleteByIds(ids) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean publish(Long id) {
        BusinessConfig entity = businessConfigMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setState(BusinessConfig.STATE_PUBLISHED);
        log.info("发布业务配置, id={}, configType={}", id, entity.getConfigType());
        return businessConfigMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean publishBatch(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        log.info("批量发布业务配置, ids={}", ids);
        return businessConfigMapper.publishByIds(ids, "system") > 0;
    }
}
