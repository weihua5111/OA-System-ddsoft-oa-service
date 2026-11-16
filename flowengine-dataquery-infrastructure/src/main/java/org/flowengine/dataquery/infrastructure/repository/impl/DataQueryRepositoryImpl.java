package org.flowengine.dataquery.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.dataquery.domain.common.PageResult;
import org.flowengine.dataquery.domain.entity.DataQueryConfig;
import org.flowengine.dataquery.domain.ports.DataQueryRepository;
import org.flowengine.dataquery.infrastructure.mapper.DataQueryMapper;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryPO;
import org.flowengine.dataquery.infrastructure.persistence.converter.DataQueryConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 查询系统配置仓储实现。
 * 20261116-chenweihua：显式 del_flag 条件 + 显式逻辑删除（全站约定不加 @TableLogic）；
 * 租户隔离交给全局 TenantLineInnerInterceptor（PO 带 tenant_id，这里不重复过滤）。
 */
@RequiredArgsConstructor
@Repository
public class DataQueryRepositoryImpl implements DataQueryRepository {

    private final DataQueryMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public PageResult<DataQueryConfig> selectPage(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<DataQueryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryPO::getDelFlag, NOT_DELETED)
                .like(StringUtils.isNotBlank(keyword), DataQueryPO::getSysName, keyword)
                .orderByDesc(DataQueryPO::getCreateTime)
                .orderByDesc(DataQueryPO::getId);
        Page<DataQueryPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(DataQueryConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public DataQueryConfig selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<DataQueryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryPO::getId, id)
                .eq(DataQueryPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return DataQueryConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public DataQueryConfig selectByAccessCode(String accessCode) {
        if (StringUtils.isBlank(accessCode)) {
            return null;
        }
        LambdaQueryWrapper<DataQueryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryPO::getAccessCode, accessCode)
                .eq(DataQueryPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return DataQueryConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(DataQueryConfig config) {
        DataQueryPO po = DataQueryConverter.toPO(config);
        mapper.insert(po);
        config.setId(po.getId());
        return po.getId();
    }

    @Override
    public int update(DataQueryConfig config) {
        return mapper.updateById(DataQueryConverter.toPO(config));
    }

    @Override
    public int updateStatus(Long id, String status, String updateBy) {
        LambdaUpdateWrapper<DataQueryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(DataQueryPO::getId, id)
                .eq(DataQueryPO::getDelFlag, NOT_DELETED)
                .set(DataQueryPO::getStatus, status)
                .set(DataQueryPO::getUpdateBy, updateBy)
                .set(DataQueryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int logicDelete(Long id, String updateBy) {
        LambdaUpdateWrapper<DataQueryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(DataQueryPO::getId, id)
                .eq(DataQueryPO::getDelFlag, NOT_DELETED)
                .set(DataQueryPO::getDelFlag, DELETED)
                .set(DataQueryPO::getUpdateBy, updateBy)
                .set(DataQueryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsAccessCode(String accessCode) {
        LambdaQueryWrapper<DataQueryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryPO::getAccessCode, accessCode)
                .eq(DataQueryPO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }
}
