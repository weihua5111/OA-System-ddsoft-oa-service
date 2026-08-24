package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductOrderRefundBo;
import org.flowengine.market.admin.domain.entity.OaProductOrder;
import org.flowengine.market.admin.domain.entity.OaProductOrderRefund;
import org.flowengine.market.admin.mapper.OaProductOrderMapper;
import org.flowengine.market.admin.mapper.OaProductOrderRefundMapper;
import org.flowengine.market.admin.service.IOaProductOrderRefundService;
import org.springframework.stereotype.Service;

/**
 * 产品订单退款 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductOrderRefundServiceImpl implements IOaProductOrderRefundService {

    private final OaProductOrderRefundMapper refundMapper;
    private final OaProductOrderMapper orderMapper;

    @Override
    public IPage<OaProductOrderRefund> queryPageList(OaProductOrderRefundBo bo) {
        LambdaQueryWrapper<OaProductOrderRefund> wrapper = new LambdaQueryWrapper<>();
        if (bo.getOrderId() != null) {
            wrapper.eq(OaProductOrderRefund::getOrderId, bo.getOrderId());
        }
        if (bo.getOrderNo() != null && !bo.getOrderNo().isBlank()) {
            wrapper.eq(OaProductOrderRefund::getOrderNo, bo.getOrderNo());
        }
        if (bo.getType() != null) {
            wrapper.eq(OaProductOrderRefund::getType, bo.getType());
        }
        wrapper.orderByDesc(OaProductOrderRefund::getCreateTime);
        Page<OaProductOrderRefund> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return refundMapper.selectPage(page, wrapper);
    }

    @Override
    public OaProductOrderRefund getById(String id) {
        return refundMapper.selectById(id);
    }

    @Override
    public Boolean insert(OaProductOrderRefundBo bo) {
        OaProductOrderRefund entity = new OaProductOrderRefund();
        entity.setOrderId(bo.getOrderId());
        entity.setOrderNo(bo.getOrderNo());
        entity.setType(1);
        entity.setIllustrate(bo.getIllustrate());
        entity.setFileName(bo.getFileName());
        entity.setFilePath(bo.getFilePath());
        entity.setRefundAmount(bo.getRefundAmount());
        entity.setCreateBy(getUsername());
        entity.setCreateById(getUserId());
        return refundMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(OaProductOrderRefundBo bo) {
        OaProductOrderRefund entity = refundMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setType(bo.getType());
        entity.setIllustrate(bo.getIllustrate());
        entity.setFileName(bo.getFileName());
        entity.setFilePath(bo.getFilePath());
        entity.setRefundAmount(bo.getRefundAmount());
        entity.setUpdateBy(getUsername());
        return refundMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return refundMapper.deleteById(id) > 0;
    }

    @Override
    public Boolean approveRefund(String id) {
        OaProductOrderRefund refund = refundMapper.selectById(id);
        if (refund == null) {
            return false;
        }
        refund.setType(2);
        refund.setUpdateBy(getUsername());
        boolean result = refundMapper.updateById(refund) > 0;
        if (result) {
            OaProductOrder order = orderMapper.selectById(refund.getOrderId());
            if (order != null) {
                order.setStatus(3);
                order.setUpdateBy(getUsername());
                orderMapper.updateById(order);
            }
        }
        return result;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }

    private String getUserId() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "0";
        }
    }
}
