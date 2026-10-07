package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvFaultCode;
import org.flowengine.reservation.domain.repository.FeRsvFaultCodeRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvFaultCodeMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 故障分类树仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvFaultCodeRepositoryImpl implements FeRsvFaultCodeRepository {

    private final FeRsvFaultCodeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 启用 */
    private static final String STATUS_ENABLED = "0";

    @Override
    public List<FeRsvFaultCode> listAll() {
        LambdaQueryWrapper<FeRsvFaultCode> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCode::getDelFlag, NOT_DELETED)
                .eq(FeRsvFaultCode::getStatus, STATUS_ENABLED)
                // 按 parent_id 再按 sort 排：前端把平铺列表组装成树时，
                // 同一父节点下的子项顺序由此决定，乱序会让分类树每次刷新排列不同
                .orderByAsc(FeRsvFaultCode::getParentId)
                .orderByAsc(FeRsvFaultCode::getSort)
                .orderByAsc(FeRsvFaultCode::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvFaultCode> listByParentId(Long parentId) {
        LambdaQueryWrapper<FeRsvFaultCode> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCode::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvFaultCode::getSort)
                .orderByAsc(FeRsvFaultCode::getId);
        if (parentId == null) {
            wrapper.isNull(FeRsvFaultCode::getParentId);
        } else {
            wrapper.eq(FeRsvFaultCode::getParentId, parentId);
        }
        return mapper.selectList(wrapper);
    }

    @Override
    public List<Long> listAncestorIds(Long id) {
        if (id == null) {
            return List.of();
        }
        return mapper.selectAncestorIds(id);
    }

    @Override
    public FeRsvFaultCode selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFaultCode> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCode::getId, id)
                .eq(FeRsvFaultCode::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public FeRsvFaultCode selectByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFaultCode> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCode::getCode, code)
                .eq(FeRsvFaultCode::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public Long insert(FeRsvFaultCode faultCode) {
        mapper.insert(faultCode);
        return faultCode.getId();
    }

    @Override
    public int update(FeRsvFaultCode faultCode) {
        return mapper.updateById(faultCode);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvFaultCode> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFaultCode::getId, id)
                .eq(FeRsvFaultCode::getDelFlag, NOT_DELETED)
                .set(FeRsvFaultCode::getDelFlag, DELETED)
                .set(FeRsvFaultCode::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean hasChildren(Long parentId) {
        if (parentId == null) {
            return false;
        }
        LambdaQueryWrapper<FeRsvFaultCode> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCode::getParentId, parentId)
                .eq(FeRsvFaultCode::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}