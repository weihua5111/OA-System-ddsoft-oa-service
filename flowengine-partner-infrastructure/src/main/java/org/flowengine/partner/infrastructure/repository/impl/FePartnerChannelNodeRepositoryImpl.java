package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChannelNode;
import org.flowengine.partner.domain.repository.FePartnerChannelNodeRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerChannelNodePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerChannelNodeConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerChannelNodeMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 渠道结构节点仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：树形资源——分页只分根节点（parent_id IS NULL），total=根数；
 * 子孙由应用层用 selectAllByOwner 组装；删除级联由应用层收集子孙 id 后调 deleteByIds。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerChannelNodeRepositoryImpl implements FePartnerChannelNodeRepository {

    private final FePartnerChannelNodeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerChannelNodePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerChannelNodePO::getName),
            Map.entry("amount", FePartnerChannelNodePO::getAmount),
            Map.entry("createTime", FePartnerChannelNodePO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerChannelNode> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 String keyword, String level, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerChannelNodePO> wrapper = new LambdaQueryWrapper<FePartnerChannelNodePO>()
                .eq(FePartnerChannelNodePO::getDelFlag, NOT_DELETED)
                .isNull(FePartnerChannelNodePO::getParentId)
                .eq(ownerId != null, FePartnerChannelNodePO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerChannelNodePO::getDeptId, deptId)
                .eq(StringUtils.isNotBlank(level), FePartnerChannelNodePO::getLevel, level)
                .and(StringUtils.isNotBlank(keyword), w -> w
                        .like(FePartnerChannelNodePO::getName, keyword)
                        .or().like(FePartnerChannelNodePO::getRegion, keyword));
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerChannelNodePO::getId, FePartnerChannelNodePO::getCreateTime);
        Page<FePartnerChannelNodePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerChannelNodeConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerChannelNode selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerChannelNodePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerChannelNodePO::getId, id)
                .eq(FePartnerChannelNodePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerChannelNodeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerChannelNode> selectByParentId(Long parentId) {
        if (parentId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerChannelNodePO> wrapper = new LambdaQueryWrapper<FePartnerChannelNodePO>()
                .eq(FePartnerChannelNodePO::getParentId, parentId)
                .eq(FePartnerChannelNodePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerChannelNodePO::getCreateTime)
                .orderByAsc(FePartnerChannelNodePO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerChannelNodeConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerChannelNode> selectAllByOwner(Long ownerId, Long deptId) {
        LambdaQueryWrapper<FePartnerChannelNodePO> wrapper = new LambdaQueryWrapper<FePartnerChannelNodePO>()
                .eq(FePartnerChannelNodePO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerChannelNodePO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerChannelNodePO::getDeptId, deptId)
                .orderByAsc(FePartnerChannelNodePO::getCreateTime)
                .orderByAsc(FePartnerChannelNodePO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerChannelNodeConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerChannelNode entity) {
        FePartnerChannelNodePO po = FePartnerChannelNodeConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerChannelNode entity) {
        return mapper.updateById(FePartnerChannelNodeConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerChannelNodePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerChannelNodePO::getId, ids)
                .eq(FePartnerChannelNodePO::getDelFlag, NOT_DELETED)
                .set(FePartnerChannelNodePO::getDelFlag, DELETED)
                .set(FePartnerChannelNodePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}