package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.query.BizChangeLogQuery;
import org.flowengine.crm.domain.repository.FeCrmBizChangeLogRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmBizChangeLogMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmBizChangeLogPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmBizChangeLogConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261030-chenweihua（BP-09）
 * 业务变更流水仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>流水只增不改</b>：不提供 update / delete —— 改了就没有审计价值了。
 * 「删除」是逻辑删除（del_flag），且本仓储不暴露删除入口：
 * 流水表的删除权只应留给数据治理，不应挂在业务接口上。
 */
@Repository
@RequiredArgsConstructor
public class FeCrmBizChangeLogRepositoryImpl implements FeCrmBizChangeLogRepository {

    private final FeCrmBizChangeLogMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";

    /** 列表接口的条数上限，防止动态流被一次性拉爆 */
    private static final int LIST_LIMIT = 500;

    @Override
    public Long insert(FeCrmBizChangeLog entity) {
        if (entity == null) {
            return null;
        }
        FeCrmBizChangeLogPO po = FeCrmBizChangeLogConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public PageResult<FeCrmBizChangeLog> selectPage(int pageNum, int pageSize, BizChangeLogQuery query) {
        LambdaQueryWrapper<FeCrmBizChangeLogPO> wrapper = buildWrapper(query);
        Page<FeCrmBizChangeLogPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmBizChangeLogConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmBizChangeLog> selectList(BizChangeLogQuery query) {
        LambdaQueryWrapper<FeCrmBizChangeLogPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmBizChangeLogConverter::toDomain).toList();
    }

    /**
     * 查询条件拼装。
     * 20261030-chenweihua：时间倒序 + id 倒序兜底 —— 只按时间排序时，
     * 同一秒写下的多条流水顺序不确定，刷新一次就可能换位置。
     */
    private LambdaQueryWrapper<FeCrmBizChangeLogPO> buildWrapper(BizChangeLogQuery query) {
        LambdaQueryWrapper<FeCrmBizChangeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmBizChangeLogPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmBizChangeLogPO::getCreateTime)
                    .orderByDesc(FeCrmBizChangeLogPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getBizType()), FeCrmBizChangeLogPO::getBizType, query.getBizType())
                .eq(query.getBizId() != null, FeCrmBizChangeLogPO::getBizId, query.getBizId())
                .eq(StringUtils.isNotBlank(query.getChangeType()),
                        FeCrmBizChangeLogPO::getChangeType, query.getChangeType())
                .ge(query.getTimeStart() != null, FeCrmBizChangeLogPO::getCreateTime, query.getTimeStart())
                .le(query.getTimeEnd() != null, FeCrmBizChangeLogPO::getCreateTime, query.getTimeEnd())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeCrmBizChangeLogPO::getBizName, query.getKeyword())
                        .or().like(FeCrmBizChangeLogPO::getChangeField, query.getKeyword())
                        .or().like(FeCrmBizChangeLogPO::getReason, query.getKeyword()))
                .orderByDesc(FeCrmBizChangeLogPO::getCreateTime)
                .orderByDesc(FeCrmBizChangeLogPO::getId);
        return wrapper;
    }
}
