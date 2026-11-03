package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomerOwnership;
import org.flowengine.crm.domain.query.CustomerOwnershipQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerOwnershipRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerOwnershipMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerOwnershipPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmCustomerOwnershipConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261103-chenweihua（BP-10）
 * 客户归属变更流水仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>流水只增不改</b>：不提供 update / delete —— 改了就没有审计价值了。
 */
@Repository
@RequiredArgsConstructor
public class FeCrmCustomerOwnershipRepositoryImpl implements FeCrmCustomerOwnershipRepository {

    private final FeCrmCustomerOwnershipMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";

    /** 列表接口的条数上限，防止动态流被一次性拉爆 */
    private static final int LIST_LIMIT = 500;

    @Override
    public Long insert(FeCrmCustomerOwnership entity) {
        if (entity == null) {
            return null;
        }
        FeCrmCustomerOwnershipPO po = FeCrmCustomerOwnershipConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public PageResult<FeCrmCustomerOwnership> selectPage(int pageNum, int pageSize, CustomerOwnershipQuery query) {
        LambdaQueryWrapper<FeCrmCustomerOwnershipPO> wrapper = buildWrapper(query);
        Page<FeCrmCustomerOwnershipPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmCustomerOwnershipConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmCustomerOwnership> selectList(CustomerOwnershipQuery query) {
        LambdaQueryWrapper<FeCrmCustomerOwnershipPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmCustomerOwnershipConverter::toDomain).toList();
    }

    /**
     * 查询条件拼装。
     *
     * <p>20261103-chenweihua：操作时间倒序 + id 倒序兜底 —— 只按时间排序时，
     * 同一秒写下的多条流水顺序不确定，刷新一次就可能换位置。
     */
    private LambdaQueryWrapper<FeCrmCustomerOwnershipPO> buildWrapper(CustomerOwnershipQuery query) {
        LambdaQueryWrapper<FeCrmCustomerOwnershipPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCustomerOwnershipPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmCustomerOwnershipPO::getOperateTime)
                    .orderByDesc(FeCrmCustomerOwnershipPO::getId);
        }
        wrapper.eq(query.getCustomerId() != null, FeCrmCustomerOwnershipPO::getCustomerId, query.getCustomerId())
                .eq(StringUtils.isNotBlank(query.getActionType()),
                        FeCrmCustomerOwnershipPO::getActionType, query.getActionType())
                .ge(query.getTimeStart() != null, FeCrmCustomerOwnershipPO::getOperateTime, query.getTimeStart())
                .le(query.getTimeEnd() != null, FeCrmCustomerOwnershipPO::getOperateTime, query.getTimeEnd())
                .orderByDesc(FeCrmCustomerOwnershipPO::getOperateTime)
                .orderByDesc(FeCrmCustomerOwnershipPO::getId);
        return wrapper;
    }
}
