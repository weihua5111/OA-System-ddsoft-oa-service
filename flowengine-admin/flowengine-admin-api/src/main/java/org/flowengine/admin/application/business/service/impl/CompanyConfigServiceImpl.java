package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.CompanyConfigService;
import org.flowengine.admin.domain.model.business.entity.CompanyConfigEntity;
import org.flowengine.admin.infrastructure.business.mapper.CompanyConfigMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 公司配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyConfigServiceImpl implements CompanyConfigService {

    private final CompanyConfigMapper companyConfigMapper;

    @Override
    public List<CompanyConfigEntity> list() {
        LambdaQueryWrapper<CompanyConfigEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(CompanyConfigEntity::getCreateTime);
        return companyConfigMapper.selectList(wrapper);
    }

    @Override
    public CompanyConfigEntity getById(Long id) {
        return companyConfigMapper.selectById(id);
    }

    @Override
    public CompanyConfigEntity searchByName(String name) {
        LambdaQueryWrapper<CompanyConfigEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(CompanyConfigEntity::getCompanyName, name);
        wrapper.last("LIMIT 1");
        return companyConfigMapper.selectOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "companyConfig", allEntries = true)
    public boolean save(CompanyConfigEntity entity) {
        if (entity.getId() != null) {
            return companyConfigMapper.updateById(entity) > 0;
        } else {
            return companyConfigMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "companyConfig", allEntries = true)
    public boolean deleteById(Long id) {
        return companyConfigMapper.deleteById(id) > 0;
    }
}
