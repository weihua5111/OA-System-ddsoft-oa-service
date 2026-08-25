package org.flowengine.market.application.hhy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.application.hhy.service.BusinessTypeService;
import org.flowengine.market.infrastructure.persistence.BusinessTypePO;
import org.flowengine.market.infrastructure.persistence.mapper.BusinessTypeMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 业务类型服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessTypeServiceImpl implements BusinessTypeService {

    private final BusinessTypeMapper businessTypeMapper;

    @Override
    public List<BusinessTypePO> findAll() {
        log.info("[BusinessType] 查询所有业务类型");
        LambdaQueryWrapper<BusinessTypePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BusinessTypePO::getDelFlag, 0)
               .orderByAsc(BusinessTypePO::getSort);
        return businessTypeMapper.selectList(wrapper);
    }

    @Override
    public BusinessTypePO findById(Long id) {
        log.info("[BusinessType] 查询业务类型, id={}", id);
        return businessTypeMapper.selectById(id);
    }

    @Override
    public Long create(BusinessTypePO businessType) {
        log.info("[BusinessType] 创建业务类型, name={}", businessType.getName());
        businessTypeMapper.insert(businessType);
        return businessType.getId();
    }

    @Override
    public void update(Long id, BusinessTypePO businessType) {
        log.info("[BusinessType] 更新业务类型, id={}", id);
        businessType.setId(id);
        businessTypeMapper.updateById(businessType);
    }

    @Override
    public void delete(Long id) {
        log.info("[BusinessType] 删除业务类型, id={}", id);
        // 逻辑删除
        LambdaUpdateWrapper<BusinessTypePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(BusinessTypePO::getId, id)
               .set(BusinessTypePO::getDelFlag, 1);
        businessTypeMapper.update(null, wrapper);
    }
}
