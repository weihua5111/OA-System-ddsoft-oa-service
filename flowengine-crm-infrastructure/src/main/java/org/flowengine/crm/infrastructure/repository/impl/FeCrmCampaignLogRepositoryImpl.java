package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCampaignLog;
import org.flowengine.crm.domain.query.CampaignLogQuery;
import org.flowengine.crm.domain.repository.FeCrmCampaignLogRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmCampaignLogMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCampaignLogPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmCampaignLogConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 20261030-chenweihua
 * 营销活动日志仓储实现。
 *
 * <p>零 XML、零裸 SQL：条件全部用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmCampaignLogRepositoryImpl implements FeCrmCampaignLogRepository {

    private final FeCrmCampaignLogMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeCrmCampaignLog selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmCampaignLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCampaignLogPO::getId, id)
                .eq(FeCrmCampaignLogPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmCampaignLogConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeCrmCampaignLog> selectPage(int pageNum, int pageSize, CampaignLogQuery query) {
        LambdaQueryWrapper<FeCrmCampaignLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCampaignLogPO::getDelFlag, NOT_DELETED);
        if (query != null && query.getCampaignId() != null) {
            wrapper.eq(FeCrmCampaignLogPO::getCampaignId, query.getCampaignId());
        }
        // 日志是「先发先看」的流水，倒序才符合原型里最新一条在最上面
        wrapper.orderByDesc(FeCrmCampaignLogPO::getCreateTime).orderByDesc(FeCrmCampaignLogPO::getId);
        Page<FeCrmCampaignLogPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmCampaignLogConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeCrmCampaignLog entity) {
        FeCrmCampaignLogPO po = FeCrmCampaignLogConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmCampaignLogPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmCampaignLogPO::getId, id)
                .eq(FeCrmCampaignLogPO::getDelFlag, NOT_DELETED)
                .set(FeCrmCampaignLogPO::getDelFlag, DELETED)
                .set(FeCrmCampaignLogPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
