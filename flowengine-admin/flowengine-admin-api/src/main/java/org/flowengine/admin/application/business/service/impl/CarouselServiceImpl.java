package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.CarouselService;
import org.flowengine.admin.application.dto.CarouselPageDTO;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.CarouselEntity;
import org.flowengine.admin.infrastructure.business.mapper.CarouselMapper;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 轮播图服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CarouselServiceImpl implements CarouselService {

    private final CarouselMapper carouselMapper;

    @Lazy
    @Resource
    private CarouselService self;

    @Override
    public PageVO<CarouselEntity> page(CarouselPageDTO dto) {
        Page<CarouselEntity> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        LambdaQueryWrapper<CarouselEntity> wrapper = new LambdaQueryWrapper<>();
        // 2026-08-08 修复：原 CarouselEntity.type 字段已移除（实际 DB 无此列），改为按名称模糊匹配。
        wrapper.like(StringUtils.hasText(dto.getName()), CarouselEntity::getName, dto.getName())
               .orderByDesc(CarouselEntity::getCreateTime);
        Page<CarouselEntity> result = carouselMapper.selectPage(page, wrapper);
        return PageVO.of(result.getRecords(), result.getTotal(), (long) dto.getPageNum(), (long) dto.getPageSize());
    }

    @Override
    public List<CarouselEntity> listAll() {
        return carouselMapper.selectList(new LambdaQueryWrapper<>());
    }

    @Override
    public List<CarouselEntity> listEnabled() {
        LambdaQueryWrapper<CarouselEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CarouselEntity::getStatus, CarouselEntity.STATUS_ENABLED)
               // 2026-08-08 修复：原 sort 字段已重命名为 sort_order，匹配 PostgreSQL 列名。
               .orderByAsc(CarouselEntity::getSortOrder);
        return carouselMapper.selectList(wrapper);
    }

    @Override
    public List<CarouselEntity> listByType(String type) {
        // 2026-08-08 修复：原 CarouselEntity.type 字段已移除（实际 DB 无 type 列），
        // 该方法保留兼容签名，但退化为按名称匹配 type（如果上层仍按 type 过滤）或返回全部。
        LambdaQueryWrapper<CarouselEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(type), CarouselEntity::getName, type)
               .orderByAsc(CarouselEntity::getSortOrder);
        return carouselMapper.selectList(wrapper);
    }

    @Override
    public List<CarouselEntity> listEnabledByType(String type) {
        // 2026-08-08 修复：同上，type 字段已移除，按名称过滤兼容调用。
        LambdaQueryWrapper<CarouselEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(type), CarouselEntity::getName, type)
               .eq(CarouselEntity::getStatus, CarouselEntity.STATUS_ENABLED)
               .orderByAsc(CarouselEntity::getSortOrder);
        return carouselMapper.selectList(wrapper);
    }

    @Override
    public CarouselEntity getById(Long id) {
        return carouselMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveCarousel(Object dto) {
        CarouselEntity entity;
        if (dto instanceof CarouselEntity entityDirect) {
            entity = entityDirect;
        } else if (dto instanceof org.flowengine.admin.application.dto.CarouselSaveDTO saveDto) {
            entity = saveDto.toEntity();
        } else {
            return;
        }
        if (entity.getId() != null) {
            carouselMapper.updateById(entity);
        } else {
            carouselMapper.insert(entity);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCarousel(Long id) {
        return carouselMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBatch(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        return carouselMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        CarouselEntity entity = carouselMapper.selectById(id);
        if (entity != null) {
            entity.setStatus(CarouselEntity.STATUS_ENABLED);
            return carouselMapper.updateById(entity) > 0;
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        CarouselEntity entity = carouselMapper.selectById(id);
        if (entity != null) {
            entity.setStatus(CarouselEntity.STATUS_DISABLED);
            return carouselMapper.updateById(entity) > 0;
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleStatus(Long id) {
        CarouselEntity entity = carouselMapper.selectById(id);
        if (entity != null) {
            int newStatus = entity.getStatus() == CarouselEntity.STATUS_ENABLED
                    ? CarouselEntity.STATUS_DISABLED
                    : CarouselEntity.STATUS_ENABLED;
            entity.setStatus(newStatus);
            return carouselMapper.updateById(entity) > 0;
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSort(Long id, Integer sort) {
        CarouselEntity entity = carouselMapper.selectById(id);
        if (entity != null) {
            // 2026-08-08 修复：sort 字段已重命名为 sort_order，与 PostgreSQL 列名一致。
            entity.setSortOrder(sort);
            return carouselMapper.updateById(entity) > 0;
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchUpdateSort(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        for (int i = 0; i < ids.size(); i++) {
            CarouselEntity entity = carouselMapper.selectById(ids.get(i));
            if (entity != null) {
                // 2026-08-08 修复：sort → sortOrder
                entity.setSortOrder(i);
                carouselMapper.updateById(entity);
            }
        }
        return true;
    }

    @Override
    public CarouselEntity export(Long id) {
        return carouselMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CarouselEntity importCarousel(CarouselEntity carousel) {
        carouselMapper.insert(carousel);
        return carousel;
    }
}
