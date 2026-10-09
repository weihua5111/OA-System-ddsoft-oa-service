package org.flowengine.reservation.infrastructure.repository.impl;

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
import org.flowengine.reservation.infrastructure.persistence.FeRsvFaultCodePO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvFaultCodeConverter;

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
        LambdaQueryWrapper<FeRsvFaultCodePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCodePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvFaultCodePO::getStatus, STATUS_ENABLED)
                // 按 parent_id 再按 sort 排：前端把平铺列表组装成树时，
                // 同一父节点下的子项顺序由此决定，乱序会让分类树每次刷新排列不同
                .orderByAsc(FeRsvFaultCodePO::getParentId)
                .orderByAsc(FeRsvFaultCodePO::getSort)
                .orderByAsc(FeRsvFaultCodePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvFaultCodeConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvFaultCode> listByParentId(Long parentId) {
        LambdaQueryWrapper<FeRsvFaultCodePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCodePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvFaultCodePO::getSort)
                .orderByAsc(FeRsvFaultCodePO::getId);
        if (parentId == null) {
            wrapper.isNull(FeRsvFaultCodePO::getParentId);
        } else {
            wrapper.eq(FeRsvFaultCodePO::getParentId, parentId);
        }
        return mapper.selectList(wrapper).stream().map(FeRsvFaultCodeConverter::toDomain).toList();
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
        LambdaQueryWrapper<FeRsvFaultCodePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCodePO::getId, id)
                .eq(FeRsvFaultCodePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvFaultCodeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeRsvFaultCode selectByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFaultCodePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCodePO::getCode, code)
                .eq(FeRsvFaultCodePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvFaultCodeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FeRsvFaultCode faultCode) {
        FeRsvFaultCodePO _po = FeRsvFaultCodeConverter.toPO(faultCode);
        mapper.insert(_po);
        faultCode.setId(_po.getId());
        return faultCode.getId();
    }

    @Override
    public int update(FeRsvFaultCode faultCode) {
        return mapper.updateById(FeRsvFaultCodeConverter.toPO(faultCode));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvFaultCodePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFaultCodePO::getId, id)
                .eq(FeRsvFaultCodePO::getDelFlag, NOT_DELETED)
                .set(FeRsvFaultCodePO::getDelFlag, DELETED)
                .set(FeRsvFaultCodePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvFaultCodeConverter.toPO(null), wrapper);
    }

    @Override
    public boolean hasChildren(Long parentId) {
        if (parentId == null) {
            return false;
        }
        LambdaQueryWrapper<FeRsvFaultCodePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFaultCodePO::getParentId, parentId)
                .eq(FeRsvFaultCodePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}
