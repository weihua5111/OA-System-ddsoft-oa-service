package org.flowengine.application.oa.market.service.impl;

import org.flowengine.domain.po.oaproject.market.FeMarketProductPricePO;
import org.flowengine.domain.po.oaproject.market.FeMarketProductPriceLogPO;
import org.flowengine.domain.repository.oaproject.market.MarketPriceRepository;
import org.flowengine.application.oa.market.dto.*;
import org.flowengine.application.oa.market.service.MarketPriceAppService;
import org.flowengine.common.core.exception.ServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 市场产品价格应用服务实现
 *
 * @author 陈伟华
 */
@Service
public class MarketPriceAppServiceImpl implements MarketPriceAppService {

    private static final Logger log = LoggerFactory.getLogger(MarketPriceAppServiceImpl.class);
    private final MarketPriceRepository priceRepository;

    public MarketPriceAppServiceImpl(MarketPriceRepository priceRepository) {
        this.priceRepository = priceRepository;
    }

    @Override
    public PriceListResp listPrices(PriceQueryDTO query) {
        log.info("查询价格列表: pageNo={}, pageSize={}, priceName={}",
                query.getPageNo(), query.getPageSize(), query.getPriceName());

        PriceListResp resp = new PriceListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());

        List<FeMarketProductPricePO> allList = priceRepository.selectPriceList();
        List<FeMarketProductPricePO> filtered = allList.stream()
                .filter(p -> query.getProductId() == null || (p.getProductId() != null && p.getProductId().equals(query.getProductId())))
                .filter(p -> query.getStatus() == null || (p.getStatus() != null && p.getStatus().equals(query.getStatus())))
                .collect(Collectors.toList());

        long total = filtered.size();
        int fromIndex = (query.getPageNo() - 1) * query.getPageSize();
        int toIndex = Math.min(fromIndex + query.getPageSize(), filtered.size());
        List<FeMarketProductPricePO> pageList = fromIndex < filtered.size() ? filtered.subList(fromIndex, toIndex) : new ArrayList<>();

        resp.setTotal(total);
        resp.setList(convertPriceList(pageList));
        return resp;
    }

    @Override
    public PriceVO getPriceDetail(Long id) {
        log.info("获取价格详情: id={}", id);
        FeMarketProductPricePO po = priceRepository.selectPriceById(id);
        if (po == null) {
            log.warn("价格不存在: id={}", id);
            return null;
        }
        return convertPriceVO(po);
    }

    @Override
    public Long createOrUpdatePrice(PriceCreateDTO dto, Long userId, String userName) {
        log.info("创建/更新价格: priceName={}, userId={}", dto.getPriceName(), userId);

        FeMarketProductPricePO po;
        if (dto.getPriceId() != null) {
            po = priceRepository.selectPriceById(dto.getPriceId());
            if (po == null) {
                log.error("价格不存在: id={}", dto.getPriceId());
                throw new ServiceException("价格不存在");
            }
        } else {
            po = new FeMarketProductPricePO();
        }

        po.setProductId(dto.getProductId());
        po.setPrice(dto.getPrice());
        po.setPriceType(dto.getPriceType());

        if (dto.getPriceId() != null) {
            priceRepository.updatePriceById(po);
            return dto.getPriceId();
        } else {
            priceRepository.insertPrice(po);
            return po.getPriceId();
        }
    }

    @Override
    public void deletePrice(Long id) {
        log.info("删除价格: id={}", id);
        priceRepository.deletePriceById(id);
    }

    @Override
    public String copyPrice(Long id, Long userId, String userName) {
        log.info("复制价格: id={}, userId={}", id, userId);

        FeMarketProductPricePO original = priceRepository.selectPriceById(id);
        if (original == null) {
            log.error("价格不存在: id={}", id);
            throw new ServiceException("价格不存在");
        }

        FeMarketProductPricePO copy = new FeMarketProductPricePO();
        copy.setProductId(original.getProductId());
        copy.setPrice(original.getPrice());
        copy.setPriceType(original.getPriceType());

        priceRepository.insertPrice(copy);
        return String.valueOf(copy.getPriceId());
    }

    @Override
    public void updatePriceStatus(PriceStatusDTO dto, Long userId, String userName) {
        log.info("更新价格状态: id={}, status={}, userId={}", dto.getId(), dto.getStatus(), userId);

        FeMarketProductPricePO po = priceRepository.selectPriceById(dto.getId());
        if (po == null) {
            log.error("价格不存在: id={}", dto.getId());
            throw new ServiceException("价格不存在");
        }

        BigDecimal oldPrice = po.getPrice();
        po.setStatus(String.valueOf(dto.getStatus()));
        priceRepository.updatePriceById(po);

        FeMarketProductPriceLogPO priceLog = new FeMarketProductPriceLogPO();
        priceLog.setProductId(po.getProductId());
        priceLog.setOldPrice(oldPrice);
        priceLog.setNewPrice(po.getPrice());
        priceLog.setOperator(String.valueOf(userId));
        priceRepository.insertPriceLog(priceLog);
    }

    @Override
    public List<PriceLogVO> getPriceLogList(Long priceId) {
        log.info("获取价格变更日志: priceId={}", priceId);
        List<FeMarketProductPriceLogPO> poList = priceRepository.selectPriceLogList();
        return convertPriceLogList(poList.stream()
                .filter(p -> p.getProductId() != null && p.getProductId().equals(priceId))
                .collect(Collectors.toList()));
    }

    private List<PriceVO> convertPriceList(List<FeMarketProductPricePO> poList) {
        if (poList == null || poList.isEmpty()) {
            return new ArrayList<>();
        }
        return poList.stream().map(this::convertPriceVO).collect(Collectors.toList());
    }

    private PriceVO convertPriceVO(FeMarketProductPricePO po) {
        if (po == null) {
            return null;
        }
        PriceVO vo = new PriceVO();
        vo.setPriceId(po.getPriceId());
        vo.setProductId(po.getProductId());
        vo.setPrice(po.getPrice());
        vo.setPriceType(po.getPriceType());
        vo.setStatus(po.getStatus());
        return vo;
    }

    private List<PriceLogVO> convertPriceLogList(List<FeMarketProductPriceLogPO> poList) {
        if (poList == null || poList.isEmpty()) {
            return new ArrayList<>();
        }
        return poList.stream().map(this::convertPriceLogVO).collect(Collectors.toList());
    }

    private PriceLogVO convertPriceLogVO(FeMarketProductPriceLogPO po) {
        if (po == null) {
            return null;
        }
        PriceLogVO vo = new PriceLogVO();
        vo.setLogId(po.getLogId());
        vo.setProductId(po.getProductId());
        vo.setOldPrice(po.getOldPrice());
        vo.setNewPrice(po.getNewPrice());
        vo.setOperator(po.getOperator());
        return vo;
    }
}
