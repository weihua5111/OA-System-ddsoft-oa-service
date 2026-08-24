package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductPriceBo;
import org.flowengine.market.admin.domain.entity.OaProductPrice;
import org.flowengine.market.admin.domain.vo.OaProductPriceVo;
import org.flowengine.market.admin.mapper.OaProductPriceMapper;
import org.flowengine.market.admin.service.IOaProductPriceService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

/**
 * 产品价格方案 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductPriceServiceImpl implements IOaProductPriceService {

    private final OaProductPriceMapper priceMapper;
    private final ObjectMapper objectMapper;

    @Override
    public IPage<OaProductPrice> queryPageList(OaProductPriceBo bo) {
        LambdaQueryWrapper<OaProductPrice> wrapper = new LambdaQueryWrapper<>();
        if (bo.getName() != null && !bo.getName().isBlank()) {
            wrapper.like(OaProductPrice::getName, bo.getName());
        }
        if (bo.getProductName() != null && !bo.getProductName().isBlank()) {
            wrapper.like(OaProductPrice::getProductName, bo.getProductName());
        }
        if (bo.getProductId() != null) {
            wrapper.eq(OaProductPrice::getProductId, bo.getProductId());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProductPrice::getStatus, bo.getStatus());
        }
        if (bo.getCreateBy() != null && !bo.getCreateBy().isBlank()) {
            wrapper.eq(OaProductPrice::getCreateBy, bo.getCreateBy());
        }
        wrapper.orderByDesc(OaProductPrice::getCreateTime);
        Page<OaProductPrice> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return priceMapper.selectPage(page, wrapper);
    }

    @Override
    public List<OaProductPrice> queryList(OaProductPriceBo bo) {
        LambdaQueryWrapper<OaProductPrice> wrapper = new LambdaQueryWrapper<>();
        if (bo.getName() != null && !bo.getName().isBlank()) {
            wrapper.like(OaProductPrice::getName, bo.getName());
        }
        if (bo.getProductId() != null) {
            wrapper.eq(OaProductPrice::getProductId, bo.getProductId());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProductPrice::getStatus, bo.getStatus());
        }
        wrapper.orderByDesc(OaProductPrice::getCreateTime);
        return priceMapper.selectList(wrapper);
    }

    @Override
    public OaProductPrice getById(String id) {
        return priceMapper.selectById(id);
    }

    @Override
    public OaProductPriceVo getFormData(String id) {
        OaProductPrice price = priceMapper.selectById(id);
        if (price == null) {
            return null;
        }
        OaProductPriceVo vo = new OaProductPriceVo();
        vo.setId(price.getId() != null ? String.valueOf(price.getId()) : null);
        vo.setProductId(price.getProductId() != null ? String.valueOf(price.getProductId()) : null);
        vo.setProductPriceType(price.getProductPriceType());
        vo.setProductName(price.getProductName());
        vo.setVersionId(price.getVersionId());
        vo.setVersionName(price.getVersionName());
        vo.setUserStarRatingSwitch(price.getUserStarRatingSwitch());
        vo.setVersionSwitch(price.getVersionSwitch());
        vo.setContent(price.getContent());
        vo.setStarRatingContent(price.getStarRatingContent());
        vo.setName(price.getName());
        vo.setUrl(price.getUrl());
        vo.setIsLogin(price.getIsLogin());
        vo.setStatus(price.getStatus());
        vo.setCopyWritingUrl(price.getCopyWritingUrl());
        vo.setShoppingCartSwitch(price.getShoppingCartSwitch());
        vo.setShoppingCartWriting(price.getShoppingCartWriting());
        vo.setBuyNowSwitch(price.getBuyNowSwitch());
        vo.setBuyNowWriting(price.getBuyNowWriting());
        vo.setCustomButtonWriting(price.getCustomButtonWriting());
        vo.setCustomButtonSwitch(price.getCustomButtonSwitch());
        vo.setIndepenImageSwitch(price.getIndepenImageSwitch());
        vo.setIndepenImage(price.getIndepenImage());
        vo.setPromotionInformation(price.getPromotionInformation());
        vo.setDescription(price.getDescription());
        vo.setOperateUserId(price.getOperateUserId());
        vo.setOperateUserName(price.getOperateUserName());
        vo.setWriteOffUserId(price.getWriteOffUserId());
        vo.setWriteOffUserName(price.getWriteOffUserName());
        vo.setRefundableDays(price.getRefundableDays());
        vo.setPaymentNotificationEmail(price.getPaymentNotificationEmail());
        vo.setCustomerServiceId(price.getCustomerServiceId());
        vo.setCustomerServiceName(price.getCustomerServiceName());
        vo.setMenuId(price.getMenuId());
        vo.setPreferentialPriceSwitch(price.getPreferentialPriceSwitch());
        vo.setMarketPriceSwitch(price.getMarketPriceSwitch());
        vo.setPreferentialPriceCopywriting(price.getPreferentialPriceCopywriting());
        vo.setMarketPriceCopywriting(price.getMarketPriceCopywriting());
        vo.setPreferentialPricePromptCopywriting(price.getPreferentialPricePromptCopywriting());
        vo.setMarketPricePromptCopywriting(price.getMarketPricePromptCopywriting());
        vo.setCreateBy(price.getCreateBy());
        vo.setCreateTime(price.getCreateTime());
        vo.setUpdateBy(price.getUpdateBy());
        vo.setUpdateTime(price.getUpdateTime());
        return vo;
    }

    @Override
    public Boolean insert(OaProductPriceBo bo) {
        OaProductPrice entity = new OaProductPrice();
        entity.setProductId(bo.getProductId());
        entity.setProductPriceType(bo.getProductPriceType());
        entity.setProductName(bo.getProductName());
        entity.setVersionId(bo.getVersionId());
        entity.setVersionName(bo.getVersionName());
        entity.setUserStarRatingSwitch(bo.getUserStarRatingSwitch());
        entity.setVersionSwitch(bo.getVersionSwitch());
        entity.setContent(bo.getContent());
        entity.setStarRatingContent(bo.getStarRatingContent());
        entity.setName(bo.getName());
        entity.setUrl(bo.getUrl());
        entity.setIsLogin(bo.getIsLogin());
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : 0);
        entity.setCopyWritingUrl(bo.getCopyWritingUrl());
        entity.setShoppingCartSwitch(bo.getShoppingCartSwitch());
        entity.setShoppingCartWriting(bo.getShoppingCartWriting());
        entity.setBuyNowSwitch(bo.getBuyNowSwitch());
        entity.setBuyNowWriting(bo.getBuyNowWriting());
        entity.setCustomButtonWriting(bo.getCustomButtonWriting());
        entity.setCustomButtonSwitch(bo.getCustomButtonSwitch());
        entity.setIndepenImageSwitch(bo.getIndepenImageSwitch());
        entity.setIndepenImage(bo.getIndepenImage());
        entity.setPromotionInformation(bo.getPromotionInformation());
        entity.setDescription(bo.getDescription());
        entity.setOperateUserId(bo.getOperateUserId());
        entity.setOperateUserName(bo.getOperateUserName());
        entity.setWriteOffUserId(bo.getWriteOffUserId());
        entity.setWriteOffUserName(bo.getWriteOffUserName());
        entity.setRefundableDays(bo.getRefundableDays());
        entity.setPaymentNotificationEmail(bo.getPaymentNotificationEmail());
        entity.setCustomerServiceId(bo.getCustomerServiceId());
        entity.setCustomerServiceName(bo.getCustomerServiceName());
        entity.setMenuId(bo.getMenuId());
        entity.setPreferentialPriceSwitch(bo.getPreferentialPriceSwitch());
        entity.setMarketPriceSwitch(bo.getMarketPriceSwitch());
        entity.setPreferentialPriceCopywriting(bo.getPreferentialPriceCopywriting());
        entity.setMarketPriceCopywriting(bo.getMarketPriceCopywriting());
        entity.setPreferentialPricePromptCopywriting(bo.getPreferentialPricePromptCopywriting());
        entity.setMarketPricePromptCopywriting(bo.getMarketPricePromptCopywriting());
        entity.setCreateBy(getUsername());
        return priceMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(OaProductPriceBo bo) {
        OaProductPrice entity = priceMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setProductId(bo.getProductId());
        entity.setProductPriceType(bo.getProductPriceType());
        entity.setProductName(bo.getProductName());
        entity.setVersionId(bo.getVersionId());
        entity.setVersionName(bo.getVersionName());
        entity.setUserStarRatingSwitch(bo.getUserStarRatingSwitch());
        entity.setVersionSwitch(bo.getVersionSwitch());
        entity.setContent(bo.getContent());
        entity.setStarRatingContent(bo.getStarRatingContent());
        entity.setName(bo.getName());
        entity.setUrl(bo.getUrl());
        entity.setIsLogin(bo.getIsLogin());
        entity.setStatus(bo.getStatus());
        entity.setCopyWritingUrl(bo.getCopyWritingUrl());
        entity.setShoppingCartSwitch(bo.getShoppingCartSwitch());
        entity.setShoppingCartWriting(bo.getShoppingCartWriting());
        entity.setBuyNowSwitch(bo.getBuyNowSwitch());
        entity.setBuyNowWriting(bo.getBuyNowWriting());
        entity.setCustomButtonWriting(bo.getCustomButtonWriting());
        entity.setCustomButtonSwitch(bo.getCustomButtonSwitch());
        entity.setIndepenImageSwitch(bo.getIndepenImageSwitch());
        entity.setIndepenImage(bo.getIndepenImage());
        entity.setPromotionInformation(bo.getPromotionInformation());
        entity.setDescription(bo.getDescription());
        entity.setOperateUserId(bo.getOperateUserId());
        entity.setOperateUserName(bo.getOperateUserName());
        entity.setWriteOffUserId(bo.getWriteOffUserId());
        entity.setWriteOffUserName(bo.getWriteOffUserName());
        entity.setRefundableDays(bo.getRefundableDays());
        entity.setPaymentNotificationEmail(bo.getPaymentNotificationEmail());
        entity.setCustomerServiceId(bo.getCustomerServiceId());
        entity.setCustomerServiceName(bo.getCustomerServiceName());
        entity.setMenuId(bo.getMenuId());
        entity.setPreferentialPriceSwitch(bo.getPreferentialPriceSwitch());
        entity.setMarketPriceSwitch(bo.getMarketPriceSwitch());
        entity.setPreferentialPriceCopywriting(bo.getPreferentialPriceCopywriting());
        entity.setMarketPriceCopywriting(bo.getMarketPriceCopywriting());
        entity.setPreferentialPricePromptCopywriting(bo.getPreferentialPricePromptCopywriting());
        entity.setMarketPricePromptCopywriting(bo.getMarketPricePromptCopywriting());
        entity.setUpdateBy(getUsername());
        return priceMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return priceMapper.deleteById(id) > 0;
    }

    @Override
    public Boolean copyById(String id) {
        OaProductPrice original = priceMapper.selectById(id);
        if (original == null) {
            return false;
        }
        OaProductPrice copy = new OaProductPrice();
        copy.setProductId(original.getProductId() != null ? String.valueOf(original.getProductId()) : null);
        copy.setProductName(original.getProductName());
        copy.setVersionId(original.getVersionId());
        copy.setVersionName(original.getVersionName());
        copy.setUserStarRatingSwitch(original.getUserStarRatingSwitch());
        copy.setVersionSwitch(original.getVersionSwitch());
        copy.setContent(original.getContent());
        copy.setStarRatingContent(original.getStarRatingContent());
        copy.setName(original.getName() + "_副本");
        copy.setUrl(original.getUrl());
        copy.setIsLogin(original.getIsLogin());
        copy.setStatus(0);
        copy.setCopyWritingUrl(original.getCopyWritingUrl());
        copy.setShoppingCartSwitch(original.getShoppingCartSwitch());
        copy.setShoppingCartWriting(original.getShoppingCartWriting());
        copy.setBuyNowSwitch(original.getBuyNowSwitch());
        copy.setBuyNowWriting(original.getBuyNowWriting());
        copy.setCustomButtonWriting(original.getCustomButtonWriting());
        copy.setCustomButtonSwitch(original.getCustomButtonSwitch());
        copy.setIndepenImageSwitch(original.getIndepenImageSwitch());
        copy.setIndepenImage(original.getIndepenImage());
        copy.setPromotionInformation(original.getPromotionInformation());
        copy.setDescription(original.getDescription());
        copy.setOperateUserId(original.getOperateUserId());
        copy.setOperateUserName(original.getOperateUserName());
        copy.setWriteOffUserId(original.getWriteOffUserId());
        copy.setWriteOffUserName(original.getWriteOffUserName());
        copy.setRefundableDays(original.getRefundableDays());
        copy.setPaymentNotificationEmail(original.getPaymentNotificationEmail());
        copy.setCustomerServiceId(original.getCustomerServiceId());
        copy.setCustomerServiceName(original.getCustomerServiceName());
        copy.setMenuId(original.getMenuId());
        copy.setPreferentialPriceSwitch(original.getPreferentialPriceSwitch());
        copy.setMarketPriceSwitch(original.getMarketPriceSwitch());
        copy.setPreferentialPriceCopywriting(original.getPreferentialPriceCopywriting());
        copy.setMarketPriceCopywriting(original.getMarketPriceCopywriting());
        copy.setPreferentialPricePromptCopywriting(original.getPreferentialPricePromptCopywriting());
        copy.setMarketPricePromptCopywriting(original.getMarketPricePromptCopywriting());
        copy.setCreateBy(getUsername());
        return priceMapper.insert(copy) > 0;
    }

    @Override
    public Boolean updateStatus(String id, Integer status) {
        OaProductPrice entity = priceMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setStatus(status);
        entity.setUpdateBy(getUsername());
        return priceMapper.updateById(entity) > 0;
    }

    @Override
    public Map<String, Object> getPriceCount(String priceId, String selectIds, Integer number) {
        Map<String, Object> result = new HashMap<>();
        OaProductPrice price = priceMapper.selectById(priceId);
        if (price == null || price.getContent() == null) {
            result.put("price", BigDecimal.ZERO);
            result.put("preferentialPrice", BigDecimal.ZERO);
            return result;
        }
        BigDecimal totalPrice = BigDecimal.ZERO;
        try {
            JsonNode contentNode = objectMapper.readTree(price.getContent());
            if (selectIds != null && !selectIds.isBlank() && contentNode.isArray()) {
                String[] selectedIds = selectIds.split(",");
                for (String selectedId : selectedIds) {
                    for (JsonNode groupNode : contentNode) {
                        JsonNode listNode = groupNode.get("list");
                        if (listNode != null && listNode.isArray()) {
                            for (JsonNode itemNode : listNode) {
                                JsonNode idNode = itemNode.get("id");
                                if (idNode != null && selectedId.equals(idNode.asText())) {
                                    JsonNode priceNode = itemNode.get("price");
                                    if (priceNode != null && !priceNode.isNull()) {
                                        BigDecimal itemPrice = priceNode.decimalValue();
                                        if (itemPrice != null) {
                                            totalPrice = totalPrice.add(itemPrice);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("计算价格异常", e);
        }
        BigDecimal multiplied = totalPrice.multiply(new BigDecimal(number));
        result.put("price", multiplied);
        result.put("preferentialPrice", multiplied);
        return result;
    }

    @Override
    public List<OaProductPrice> queryBindingVersionList(String id) {
        return new ArrayList<>();
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
