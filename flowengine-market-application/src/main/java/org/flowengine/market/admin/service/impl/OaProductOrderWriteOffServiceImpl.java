package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductOrderWriteOffBo;
import org.flowengine.market.admin.domain.entity.OaProductOrder;
import org.flowengine.market.admin.domain.entity.OaProductOrderWriteOff;
import org.flowengine.market.admin.mapper.OaProductOrderMapper;
import org.flowengine.market.admin.mapper.OaProductOrderWriteOffMapper;
import org.flowengine.market.admin.service.IOaProductOrderWriteOffService;
import org.springframework.stereotype.Service;

/**
 * 产品订单核销 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductOrderWriteOffServiceImpl implements IOaProductOrderWriteOffService {

    private final OaProductOrderWriteOffMapper writeOffMapper;
    private final OaProductOrderMapper orderMapper;

    @Override
    public IPage<OaProductOrderWriteOff> queryPageList(OaProductOrderWriteOffBo bo) {
        LambdaQueryWrapper<OaProductOrderWriteOff> wrapper = new LambdaQueryWrapper<>();
        if (bo.getOrderId() != null) {
            wrapper.eq(OaProductOrderWriteOff::getOrderId, bo.getOrderId());
        }
        if (bo.getOrderNo() != null && !bo.getOrderNo().isBlank()) {
            wrapper.eq(OaProductOrderWriteOff::getOrderNo, bo.getOrderNo());
        }
        if (bo.getType() != null) {
            wrapper.eq(OaProductOrderWriteOff::getType, bo.getType());
        }
        wrapper.orderByDesc(OaProductOrderWriteOff::getCreateTime);
        Page<OaProductOrderWriteOff> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return writeOffMapper.selectPage(page, wrapper);
    }

    @Override
    public OaProductOrderWriteOff getById(String id) {
        return writeOffMapper.selectById(id);
    }

    @Override
    public Boolean insert(OaProductOrderWriteOffBo bo) {
        OaProductOrderWriteOff entity = new OaProductOrderWriteOff();
        entity.setOrderId(bo.getOrderId());
        entity.setOrderNo(bo.getOrderNo());
        entity.setType(bo.getType());
        entity.setIllustrate(bo.getIllustrate());
        entity.setFileName(bo.getFileName());
        entity.setFilePath(bo.getFilePath());
        entity.setCreateBy(getUsername());
        entity.setCreateById(getUserId());
        boolean result = writeOffMapper.insert(entity) > 0;
        if (result) {
            OaProductOrder order = orderMapper.selectById(bo.getOrderId());
            if (order != null) {
                if (bo.getType() == 1) {
                    order.setStatus(2);
                } else if (bo.getType() == 2) {
                    order.setStatus(1);
                }
                order.setUpdateBy(getUsername());
                orderMapper.updateById(order);
            }
        }
        return result;
    }

    @Override
    public Boolean deleteById(String id) {
        return writeOffMapper.deleteById(id) > 0;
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
