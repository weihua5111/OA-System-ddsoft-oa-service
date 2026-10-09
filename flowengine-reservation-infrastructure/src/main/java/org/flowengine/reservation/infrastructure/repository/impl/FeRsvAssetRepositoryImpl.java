package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvAsset;
import org.flowengine.reservation.domain.repository.FeRsvAssetRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvAssetMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvAssetPO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvAssetConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 资产仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvAssetRepositoryImpl implements FeRsvAssetRepository {

    private final FeRsvAssetMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeRsvAsset selectByAssetNo(String assetNo) {
        if (StringUtils.isBlank(assetNo)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvAssetPO::getAssetNo, assetNo)
                .eq(FeRsvAssetPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvAssetConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeRsvAsset selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvAssetPO::getId, id)
                .eq(FeRsvAssetPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvAssetConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvAsset> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeRsvAssetPO::getId, ids)
                .eq(FeRsvAssetPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeRsvAssetConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvAsset> listByCategoryPrefix(String categoryPath) {
        if (StringUtils.isBlank(categoryPath)) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvAssetPO> wrapper = new LambdaQueryWrapper<>();
        // 右模糊匹配前缀：索引 idx_rsv_asset_category 若建在 category_path 上可用前缀查找
        wrapper.likeRight(FeRsvAssetPO::getCategoryPath, categoryPath)
                .eq(FeRsvAssetPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvAssetPO::getCategoryPath);
        return mapper.selectList(wrapper).stream().map(FeRsvAssetConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeRsvAsset> selectPage(int pageNum, int pageSize, String categoryPath,
                                         Long deptId, String status, String keyword) {
        LambdaQueryWrapper<FeRsvAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvAssetPO::getDelFlag, NOT_DELETED)
                .likeRight(StringUtils.isNotBlank(categoryPath), FeRsvAssetPO::getCategoryPath, categoryPath)
                .eq(deptId != null, FeRsvAssetPO::getDeptId, deptId)
                .eq(StringUtils.isNotBlank(status), FeRsvAssetPO::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvAssetPO::getAssetNo, keyword)
                        .or().like(FeRsvAssetPO::getAssetName, keyword)
                        .or().like(FeRsvAssetPO::getModel, keyword))
                .orderByDesc(FeRsvAssetPO::getCreateTime);
        Page<FeRsvAssetPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvAssetConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeRsvAsset> listWarrantyExpiringBefore(LocalDateTime deadline, int limit) {
        if (deadline == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvAssetPO::getDelFlag, NOT_DELETED)
                // status='0' 只看在用资产：已报废设备维保到期没有提醒意义
                .eq(FeRsvAssetPO::getStatus, "0")
                .isNotNull(FeRsvAssetPO::getWarrantyEnd)
                .le(FeRsvAssetPO::getWarrantyEnd, deadline)
                .orderByAsc(FeRsvAssetPO::getWarrantyEnd)
                // 必须限条数：条件宽松时（如全量资产均未设维保）可能命中全表，
                // 定时任务每轮都拉全表会把数据库拖垮
                .last("LIMIT " + normalizeLimit(limit));
        return mapper.selectList(wrapper).stream().map(FeRsvAssetConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeRsvAsset asset) {
        FeRsvAssetPO _po = FeRsvAssetConverter.toPO(asset);
        mapper.insert(_po);
        asset.setId(_po.getId());
        return asset.getId();
    }

    @Override
    public int update(FeRsvAsset asset) {
        return mapper.updateById(FeRsvAssetConverter.toPO(asset));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvAssetPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvAssetPO::getId, id)
                .eq(FeRsvAssetPO::getDelFlag, NOT_DELETED)
                .set(FeRsvAssetPO::getDelFlag, DELETED)
                .set(FeRsvAssetPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvAssetConverter.toPO(null), wrapper);
    }

    @Override
    public boolean existsByAssetNo(String assetNo, Long excludeId) {
        if (StringUtils.isBlank(assetNo)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvAssetPO::getAssetNo, assetNo)
                .eq(FeRsvAssetPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeRsvAssetPO::getId, excludeId);
        return mapper.selectCount(wrapper) > 0;
    }

    /** LIMIT 值必须夹紧：它被拼进 SQL 文本，传 0 或负数会让语法出错或等价于不限制 */
    private static int normalizeLimit(int limit) {
        if (limit <= 0) {
            return 100;
        }
        return Math.min(limit, 1000);
    }
}
