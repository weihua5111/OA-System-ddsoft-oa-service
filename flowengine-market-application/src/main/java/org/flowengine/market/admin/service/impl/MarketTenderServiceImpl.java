package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.MarketTenderBo;
import org.flowengine.market.admin.domain.bo.MarketTenderBidBo;
import org.flowengine.market.admin.domain.entity.MarketTender;
import org.flowengine.market.admin.domain.entity.MarketTenderBid;
import org.flowengine.market.admin.mapper.MarketTenderBidMapper;
import org.flowengine.market.admin.mapper.MarketTenderMapper;
import org.flowengine.market.admin.service.IMarketTenderService;
import org.flowengine.market.common.MarketConstants;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 招标 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketTenderServiceImpl implements IMarketTenderService {

    private final MarketTenderMapper tenderMapper;
    private final MarketTenderBidMapper bidMapper;

    @Override
    public IPage<MarketTender> queryPageList(MarketTenderBo bo) {
        LambdaQueryWrapper<MarketTender> wrapper = new LambdaQueryWrapper<>();
        if (bo.getTitle() != null && !bo.getTitle().isBlank()) {
            wrapper.like(MarketTender::getTitle, bo.getTitle());
        }
        if (bo.getTenderType() != null && !bo.getTenderType().isBlank()) {
            wrapper.eq(MarketTender::getTenderType, bo.getTenderType());
        }
        if (bo.getRegion() != null && !bo.getRegion().isBlank()) {
            wrapper.eq(MarketTender::getRegion, bo.getRegion());
        }
        if (bo.getIndustry() != null && !bo.getIndustry().isBlank()) {
            wrapper.eq(MarketTender::getIndustry, bo.getIndustry());
        }
        if (bo.getStatus() != null && !bo.getStatus().isBlank()) {
            wrapper.eq(MarketTender::getStatus, bo.getStatus());
        }
        wrapper.orderByDesc(MarketTender::getCreateTime);
        Page<MarketTender> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return tenderMapper.selectPage(page, wrapper);
    }

    @Override
    public MarketTender getById(String id) {
        return tenderMapper.selectById(id);
    }

    @Override
    public Boolean insert(MarketTenderBo bo) {
        MarketTender entity = new MarketTender();
        entity.setTitle(bo.getTitle());
        entity.setContent(bo.getContent());
        entity.setTenderType(bo.getTenderType());
        entity.setBudgetAmount(bo.getBudgetAmount());
        entity.setBudgetUnit(bo.getBudgetUnit());
        entity.setContactName(bo.getContactName());
        entity.setContactPhone(bo.getContactPhone());
        entity.setContactEmail(bo.getContactEmail());
        entity.setStartTime(bo.getStartTime());
        entity.setEndTime(bo.getEndTime());
        entity.setRegion(bo.getRegion());
        entity.setIndustry(bo.getIndustry());
        entity.setStatus(bo.getStatus() == null ? String.valueOf(MarketConstants.TENDER_STATUS_REGISTRATION) : bo.getStatus());
        entity.setViews(0);
        entity.setApplyCount(0);
        entity.setPublishTime(LocalDateTime.now());
        entity.setCreateBy(getUsername());
        return tenderMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(MarketTenderBo bo) {
        MarketTender entity = tenderMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setTitle(bo.getTitle());
        entity.setContent(bo.getContent());
        entity.setTenderType(bo.getTenderType());
        entity.setBudgetAmount(bo.getBudgetAmount());
        entity.setBudgetUnit(bo.getBudgetUnit());
        entity.setContactName(bo.getContactName());
        entity.setContactPhone(bo.getContactPhone());
        entity.setContactEmail(bo.getContactEmail());
        entity.setStartTime(bo.getStartTime());
        entity.setEndTime(bo.getEndTime());
        entity.setRegion(bo.getRegion());
        entity.setIndustry(bo.getIndustry());
        entity.setStatus(bo.getStatus());
        entity.setUpdateBy(getUsername());
        return tenderMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return tenderMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean apply(MarketTenderBidBo bo) {
        MarketTenderBid entity = new MarketTenderBid();
        entity.setTenderId(bo.getTenderId());
        entity.setUserId(getUserId());
        entity.setUserName(getUsername());
        entity.setCompanyName(bo.getCompanyName());
        entity.setBidAmount(bo.getBidAmount());
        entity.setBidFile(bo.getBidFile());
        entity.setProposal(bo.getProposal());
        entity.setStatus(String.valueOf(MarketConstants.BID_STATUS_PENDING));
        entity.setApplyTime(LocalDateTime.now());
        entity.setCreateBy(getUsername());
        boolean result = bidMapper.insert(entity) > 0;
        if (result) {
            tenderMapper.incrementApplyCount(bo.getTenderId());
        }
        return result;
    }

    @Override
    public IPage<MarketTenderBid> queryBidPageList(String tenderId, MarketTenderBidBo bo) {
        LambdaQueryWrapper<MarketTenderBid> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketTenderBid::getTenderId, tenderId);
        if (bo.getStatus() != null && !bo.getStatus().isBlank()) {
            wrapper.eq(MarketTenderBid::getStatus, bo.getStatus());
        }
        if (bo.getCompanyName() != null && !bo.getCompanyName().isBlank()) {
            wrapper.like(MarketTenderBid::getCompanyName, bo.getCompanyName());
        }
        wrapper.orderByDesc(MarketTenderBid::getApplyTime);
        Page<MarketTenderBid> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return bidMapper.selectPage(page, wrapper);
    }

    @Override
    public Boolean auditBid(String bidId, MarketTenderBidBo bo) {
        MarketTenderBid entity = bidMapper.selectById(bidId);
        if (entity == null) {
            return false;
        }
        entity.setStatus(bo.getStatus());
        entity.setAuditOpinion(bo.getAuditOpinion());
        entity.setAuditTime(LocalDateTime.now());
        entity.setAuditBy(getUsername());
        entity.setUpdateBy(getUsername());
        return bidMapper.updateById(entity) > 0;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }

    private Long getUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return 1L;
        }
    }
}
