package org.flowengine.api.market.product.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.api.market.product.dto.*;
import org.flowengine.api.market.product.service.IPriceAppService;
import org.flowengine.market.admin.domain.entity.OaProductPriceLog;
import org.flowengine.market.admin.domain.entity.OaProductPrice;
import org.flowengine.market.admin.domain.entity.OaProduct;
import org.flowengine.market.admin.mapper.OaProductMapper;
import org.flowengine.market.admin.mapper.OaProductPriceLogMapper;
import org.flowengine.market.admin.mapper.OaProductPriceMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 价格应用服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceAppServiceImpl implements IPriceAppService {

    private final OaProductPriceMapper priceMapper;
    private final OaProductPriceLogMapper priceLogMapper;
    private final OaProductMapper productMapper;

    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PriceListResp listPrices(PriceQueryDTO query) {
        log.info("查询价格列表: pageNum={}, pageSize={}", query.getPageNum(), query.getPageSize());

        int pageNum = query.getPageNum() != null ? query.getPageNum() : 1;
        int pageSize = query.getPageSize() != null ? query.getPageSize() : DEFAULT_PAGE_SIZE;

        List<OaProductPrice> priceList = priceMapper.selectList(
            query.getPriceName(),
            query.getProductId(),
            query.getStatus()
        );

        long total = priceMapper.selectCount(
            query.getPriceName(),
            query.getProductId(),
            query.getStatus()
        );

        List<PriceDTO> dtoList = priceList.stream()
            .map(this::toPriceDTO)
            .collect(Collectors.toList());

        PriceListResp resp = new PriceListResp();
        resp.setPageNum(pageNum);
        resp.setPageSize(pageSize);
        resp.setTotal(total);
        resp.setList(dtoList);

        return resp;
    }

    @Override
    public PriceDTO getPriceDetail(String id) {
        log.info("获取价格详情: id={}", id);

        OaProductPrice price = priceMapper.selectById(id);
        return toPriceDTO(price);
    }

    @Override
    @Transactional
    public String createPrice(PriceCreateDTO dto) {
        log.info("创建价格: priceName={}", dto.getPriceName());

        OaProductPrice price = new OaProductPrice();
        BeanUtil.copyProperties(dto, price);
        price.setId(IdUtil.fastSimpleUUID());
        price.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        price.setSoldCount(0);

        OaProduct product = productMapper.selectById(dto.getProductId());
        if (product != null) {
            price.setProductName(product.getProductName());
        }

        if (dto.getOriginalPrice() != null && dto.getPrice() != null
            && dto.getOriginalPrice().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal discountRate = dto.getPrice()
                .divide(dto.getOriginalPrice(), 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
            price.setDiscountRate(discountRate);
        }

        if (StrUtil.isNotBlank(dto.getStartTime())) {
            price.setStartTime(LocalDateTime.parse(dto.getStartTime()));
        }
        if (StrUtil.isNotBlank(dto.getEndTime())) {
            price.setEndTime(LocalDateTime.parse(dto.getEndTime()));
        }

        priceMapper.insert(price);

        logPriceChange(String.valueOf(price.getId()), String.valueOf(dto.getProductId()), 1,
            dto.getOriginalPrice(), dto.getPrice(), "创建价格");

        return price.getId().toString();
    }

    @Override
    @Transactional
    public void updatePrice(PriceUpdateDTO dto) {
        log.info("更新价格: id={}", dto.getId());

        OaProductPrice price = priceMapper.selectById(dto.getId());
        if (price == null) {
            throw new ServiceException("价格不存在");
        }

        BigDecimal oldPrice = price.getCurrentPrice();

        BeanUtil.copyProperties(dto, price, "id", "createBy", "createTime", "delFlag");

        OaProduct product = productMapper.selectById(dto.getProductId());
        if (product != null) {
            price.setProductName(product.getProductName());
        }

        if (dto.getOriginalPrice() != null && dto.getPrice() != null
            && dto.getOriginalPrice().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal discountRate = dto.getPrice()
                .divide(dto.getOriginalPrice(), 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
            price.setDiscountRate(discountRate);
        }

        if (StrUtil.isNotBlank(dto.getStartTime())) {
            price.setStartTime(LocalDateTime.parse(dto.getStartTime()));
        }
        if (StrUtil.isNotBlank(dto.getEndTime())) {
            price.setEndTime(LocalDateTime.parse(dto.getEndTime()));
        }

        priceMapper.updateById(price);

        if (dto.getPrice() != null && !dto.getPrice().equals(oldPrice)) {
            logPriceChange(String.valueOf(price.getId()), String.valueOf(price.getProductId()), 2, oldPrice,
                dto.getPrice(), "价格更新");
        }
    }

    @Override
    @Transactional
    public void deletePrice(String id) {
        log.info("删除价格: id={}", id);
        priceMapper.deleteById(id);
    }

    @Override
    @Transactional
    public void batchDeletePrices(String[] ids) {
        log.info("批量删除价格: {}", Arrays.toString(ids));

        if (ids != null && ids.length > 0) {
            for (String id : ids) {
                priceMapper.deleteById(id);
            }
        }
    }

    @Override
    @Transactional
    public String copyPrice(String id) {
        log.info("复制价格: id={}", id);

        OaProductPrice original = priceMapper.selectById(id);
        if (original == null) {
            throw new ServiceException("价格不存在");
        }

        OaProductPrice copy = new OaProductPrice();
        BeanUtil.copyProperties(original, copy);
        copy.setId(IdUtil.fastSimpleUUID());
        copy.setPriceCode(original.getPriceCode() + "_copy");
        copy.setPriceName(original.getPriceName() + "_副本");
        copy.setStatus(0);
        copy.setSoldCount(0);
        copy.setCreateTime(LocalDateTime.now());
        copy.setUpdateTime(null);
        copy.setUpdateBy(null);

        priceMapper.insert(copy);
        return copy.getId().toString();
    }

    @Override
    @Transactional
    public void changePriceStatus(String id, Integer status) {
        log.info("修改价格状态: id={}, status={}", id, status);

        OaProductPrice price = priceMapper.selectById(id);
        if (price == null) {
            throw new ServiceException("价格不存在");
        }

        Integer operateType = status == 1 ? 3 : 4;

        price.setStatus(status);
        price.setUpdateTime(LocalDateTime.now());
        priceMapper.updateById(price);

        logPriceChange(String.valueOf(price.getId()), String.valueOf(price.getProductId()), operateType,
            price.getCurrentPrice(), price.getCurrentPrice(), status == 1 ? "价格上线" : "价格下线");
    }

    @Override
    public List<PriceLogDTO> getPriceChangeLog(String priceId) {
        log.info("获取价格变更日志: priceId={}", priceId);

        List<OaProductPriceLog> logList = priceLogMapper.selectByPriceId(priceId);
        return logList.stream()
            .map(this::toPriceLogDTO)
            .collect(Collectors.toList());
    }

    @Override
    public List<DictDTO> getTypeDict() {
        List<DictDTO> dict = new ArrayList<>();

        DictDTO item1 = new DictDTO();
        item1.setLabel("标准价格");
        item1.setValue("1");
        dict.add(item1);

        DictDTO item2 = new DictDTO();
        item2.setLabel("会员价格");
        item2.setValue("2");
        dict.add(item2);

        DictDTO item3 = new DictDTO();
        item3.setLabel("批发价格");
        item3.setValue("3");
        dict.add(item3);

        DictDTO item4 = new DictDTO();
        item4.setLabel("促销价格");
        item4.setValue("4");
        dict.add(item4);

        return dict;
    }

    @Override
    public List<DictDTO> getStatusDict() {
        List<DictDTO> dict = new ArrayList<>();

        DictDTO item1 = new DictDTO();
        item1.setLabel("禁用");
        item1.setValue("0");
        dict.add(item1);

        DictDTO item2 = new DictDTO();
        item2.setLabel("启用");
        item2.setValue("1");
        dict.add(item2);

        DictDTO item3 = new DictDTO();
        item3.setLabel("草稿");
        item3.setValue("2");
        dict.add(item3);

        return dict;
    }

    /**
     * 记录价格变更日志
     */
    private void logPriceChange(String priceId, String productId, Integer operateType,
                                BigDecimal originalPrice, BigDecimal newPrice, String changeReason) {
        OaProductPriceLog log = new OaProductPriceLog();
        log.setId(IdUtil.fastSimpleUUID());
        log.setPriceId(priceId);
        log.setOperateType(operateType);
        log.setOriginalPrice(originalPrice);
        log.setNewPrice(newPrice);
        log.setChangeReason(changeReason);
        log.setOperateTime(LocalDateTime.now());

        priceLogMapper.insert(log);
    }

    /**
     * 转换为价格DTO
     */
    private PriceDTO toPriceDTO(OaProductPrice price) {
        if (price == null) {
            return null;
        }
        PriceDTO dto = new PriceDTO();
        dto.setPriceId(price.getId());
        dto.setPriceCode(price.getPriceCode());
        dto.setPriceName(price.getPriceName());
        dto.setProductId(price.getProductId());
        dto.setProductName(price.getProductName());
        dto.setPriceType(null);
        dto.setStatus(price.getStatus());
        dto.setPrice(price.getCurrentPrice());
        dto.setCostPrice(null);
        dto.setOriginalPrice(price.getOriginalPrice());
        dto.setDiscount(price.getDiscountRate() != null ?
            price.getDiscountRate().divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP).doubleValue() : null);
        dto.setMinQuantity(price.getStock());
        dto.setMaxQuantity(price.getSoldCount());
        dto.setStartTime(price.getStartTime() != null ? price.getStartTime().toString() : null);
        dto.setEndTime(price.getEndTime() != null ? price.getEndTime().toString() : null);
        dto.setSort(null);
        dto.setRemark(price.getRemark());
        dto.setCreateBy(price.getCreateBy());
        dto.setCreateTime(price.getCreateTime() != null ? price.getCreateTime().toString() : null);
        dto.setUpdateBy(price.getUpdateBy());
        dto.setUpdateTime(price.getUpdateTime() != null ? price.getUpdateTime().toString() : null);
        return dto;
    }

    /**
     * 转换为价格变更日志DTO
     */
    private PriceLogDTO toPriceLogDTO(OaProductPriceLog log) {
        if (log == null) {
            return null;
        }
        PriceLogDTO dto = new PriceLogDTO();
        dto.setId(log.getId() != null ? Long.parseLong(log.getId()) : null);
        dto.setPriceId(log.getPriceId() != null ? Long.parseLong(log.getPriceId()) : null);
        dto.setProductId(log.getPriceId() != null ? Long.parseLong(log.getPriceId()) : null);
        dto.setChangeType(log.getOperateType());
        dto.setOldPrice(log.getOriginalPrice());
        dto.setNewPrice(log.getNewPrice());
        dto.setReason(log.getChangeReason());
        dto.setOperator(log.getOperateUserName());
        dto.setCreateTime(log.getOperateTime() != null ? log.getOperateTime().toString() : null);
        return dto;
    }

    /**
     * 获取变更类型名称
     */
    private String getChangeTypeName(Integer operateType) {
        if (operateType == null) {
            return "unknown";
        }
        switch (operateType) {
            case 1:
                return "create";
            case 2:
                return "update";
            case 3:
                return "online";
            case 4:
                return "offline";
            default:
                return "unknown";
        }
    }
}
