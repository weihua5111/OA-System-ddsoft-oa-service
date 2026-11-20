package org.flowengine.dataquery.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.dataquery.domain.entity.DataQuerySource;
import org.flowengine.dataquery.domain.ports.DataQuerySourceRepository;
import org.flowengine.dataquery.infrastructure.mapper.DataQuerySourceMapper;
import org.flowengine.dataquery.infrastructure.persistence.DataQuerySourcePO;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 原表格文件仓储实现。
 *
 * <p>20261117-chenweihua：
 * <ul>
 *   <li>save 用「先物理删除同 queryId 的旧行，再插入新行」实现覆盖语义，
 *       避免依赖数据库方言的 upsert；调用方均在已有事务内，删除与插入同生共死。</li>
 *   <li>exists 只 count，不把 20MB 的 bytea 拉回应用层。</li>
 * </ul>
 */
@RequiredArgsConstructor
@Repository
public class DataQuerySourceRepositoryImpl implements DataQuerySourceRepository {

    private final DataQuerySourceMapper mapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(DataQuerySource source) {
        if (source == null || source.getQueryId() == null) {
            return;
        }
        LambdaQueryWrapper<DataQuerySourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQuerySourcePO::getQueryId, source.getQueryId());
        mapper.delete(wrapper);

        LocalDateTime now = LocalDateTime.now();
        DataQuerySourcePO po = new DataQuerySourcePO()
                .setQueryId(source.getQueryId())
                .setFileName(source.getFileName())
                .setFileSize(source.getFileSize())
                .setContent(source.getContent())
                .setTenantId(source.getTenantId())
                .setCreateTime(source.getCreateTime() == null ? now : source.getCreateTime())
                .setUpdateTime(now);
        mapper.insert(po);
    }

    @Override
    public DataQuerySource selectByQueryId(Long queryId) {
        if (queryId == null) {
            return null;
        }
        LambdaQueryWrapper<DataQuerySourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQuerySourcePO::getQueryId, queryId)
                .last("LIMIT 1");
        DataQuerySourcePO po = mapper.selectOne(wrapper);
        if (po == null) {
            return null;
        }
        return new DataQuerySource()
                .setQueryId(po.getQueryId())
                .setFileName(po.getFileName())
                .setFileSize(po.getFileSize())
                .setContent(po.getContent())
                .setTenantId(po.getTenantId())
                .setCreateTime(po.getCreateTime())
                .setUpdateTime(po.getUpdateTime());
    }

    @Override
    public boolean exists(Long queryId) {
        if (queryId == null) {
            return false;
        }
        LambdaQueryWrapper<DataQuerySourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQuerySourcePO::getQueryId, queryId);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    @Override
    public int deleteByQueryId(Long queryId) {
        if (queryId == null) {
            return 0;
        }
        LambdaQueryWrapper<DataQuerySourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQuerySourcePO::getQueryId, queryId);
        return mapper.delete(wrapper);
    }
}
