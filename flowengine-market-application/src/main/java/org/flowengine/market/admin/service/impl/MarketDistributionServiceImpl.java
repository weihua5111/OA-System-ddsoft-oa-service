package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.MarketDistributionBo;
import org.flowengine.market.admin.domain.entity.MarketDistribution;
import org.flowengine.market.admin.mapper.MarketDistributionMapper;
import org.flowengine.market.admin.service.IMarketDistributionService;
import org.springframework.stereotype.Service;

/**
 * 市场分配 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketDistributionServiceImpl implements IMarketDistributionService {

    private final MarketDistributionMapper mapper;

    @Override
    public IPage<MarketDistribution> queryPageList(MarketDistributionBo bo) {
        LambdaQueryWrapper<MarketDistribution> wrapper = new LambdaQueryWrapper<>();
        if (bo.getUserType() != null && !bo.getUserType().isBlank()) {
            wrapper.eq(MarketDistribution::getUserType, bo.getUserType());
        }
        if (bo.getUserName() != null && !bo.getUserName().isBlank()) {
            wrapper.like(MarketDistribution::getUserName, bo.getUserName());
        }
        if (bo.getMenuName() != null && !bo.getMenuName().isBlank()) {
            wrapper.like(MarketDistribution::getMenuName, bo.getMenuName());
        }
        wrapper.orderByDesc(MarketDistribution::getCreateTime);
        Page<MarketDistribution> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public MarketDistribution getById(String id) {
        return mapper.selectById(id);
    }

    @Override
    public Boolean insert(MarketDistributionBo bo) {
        MarketDistribution entity = new MarketDistribution();
        entity.setUserId(bo.getUserId());
        entity.setUserName(bo.getUserName());
        entity.setUserType(bo.getUserType());
        entity.setDeptId(bo.getDeptId());
        entity.setDeptName(bo.getDeptName());
        entity.setRoleId(bo.getRoleId());
        entity.setRoleName(bo.getRoleName());
        entity.setMenuId(bo.getMenuId());
        entity.setMenuName(bo.getMenuName());
        entity.setDistributionType(bo.getDistributionType());
        entity.setCreateBy(getUsername());
        return mapper.insert(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return mapper.deleteById(id) > 0;
    }

    @Override
    public Boolean batchInsert(MarketDistributionBo bo) {
        MarketDistribution entity = new MarketDistribution();
        entity.setUserType(bo.getUserType());
        entity.setDeptId(bo.getDeptId());
        entity.setDeptName(bo.getDeptName());
        entity.setRoleId(bo.getRoleId());
        entity.setRoleName(bo.getRoleName());
        entity.setMenuId(bo.getMenuId());
        entity.setMenuName(bo.getMenuName());
        entity.setDistributionType(bo.getDistributionType());
        entity.setCreateBy(getUsername());
        return mapper.insert(entity) > 0;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
