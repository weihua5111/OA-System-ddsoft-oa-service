package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.BusinessTypeService;
import org.flowengine.admin.domain.model.business.entity.BusinessTypeEntity;
import org.flowengine.admin.infrastructure.business.mapper.BusinessTypeMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 业务类型服务实现
 *
 * <p>20261214-恢复：原 market 模块的 BusinessTypeServiceImpl 随 8cf7a1ca0 被删。
 * 删除仍走逻辑删除（del_flag=1），与原实现一致，避免把已被分类引用的编码物理删掉。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessTypeServiceImpl implements BusinessTypeService {

    private final BusinessTypeMapper businessTypeMapper;

    @Override
    public List<BusinessTypeEntity> list() {
        LambdaQueryWrapper<BusinessTypeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(BusinessTypeEntity::getSort).orderByAsc(BusinessTypeEntity::getId);
        return businessTypeMapper.selectList(wrapper);
    }

    @Override
    public BusinessTypeEntity getById(Long id) {
        return businessTypeMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(BusinessTypeEntity businessType) {
        validate(businessType);
        assertCodeUnique(businessType.getCode(), null);
        // 新增一律启用，避免前端没传 status 时落成 0（禁用）
        if (businessType.getStatus() == null) {
            businessType.setStatus(1);
        }
        if (businessType.getSort() == null) {
            businessType.setSort(0);
        }
        businessTypeMapper.insert(businessType);
        return businessType.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, BusinessTypeEntity businessType) {
        BusinessTypeEntity existing = businessTypeMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("业务类型不存在");
        }
        validate(businessType);
        assertCodeUnique(businessType.getCode(), id);
        businessType.setId(id);
        // createBy/createTime/delFlag 不允许被前端覆盖，只按传入字段更新
        businessType.setCreateBy(null);
        businessType.setCreateTime(null);
        businessType.setDelFlag(null);
        businessTypeMapper.updateById(businessType);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        BusinessTypeEntity existing = businessTypeMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("业务类型不存在");
        }
        // @TableLogic：deleteById 会被 MP 改写成 del_flag=1
        businessTypeMapper.deleteById(id);
    }

    /** 名称与编码必填（前端只做了非空提示，接口侧兜底） */
    private void validate(BusinessTypeEntity businessType) {
        if (businessType == null) {
            throw new ServiceException("业务类型不能为空");
        }
        if (StringUtils.isBlank(businessType.getName())) {
            throw new ServiceException("业务类型名称不能为空");
        }
        if (StringUtils.isBlank(businessType.getCode())) {
            throw new ServiceException("业务类型编码不能为空");
        }
    }

    /** 编码唯一：分类表按 code 引用业务类型，重码会让「业务类型」列显示错乱 */
    private void assertCodeUnique(String code, Long excludeId) {
        LambdaQueryWrapper<BusinessTypeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BusinessTypeEntity::getCode, code)
               .ne(excludeId != null, BusinessTypeEntity::getId, excludeId);
        if (businessTypeMapper.selectCount(wrapper) > 0) {
            throw new ServiceException("业务类型编码已存在：" + code);
        }
    }
}
