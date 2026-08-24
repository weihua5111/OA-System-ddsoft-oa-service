package org.flowengine.application.business.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessPortfolioPO;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioVO;
import org.flowengine.business.domain.repository.BusinessPortfolioRepository;
import org.flowengine.business.domain.repository.BusinessSpecialRepository;
import org.flowengine.common.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 业务专题组合关联服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessSpecialPortfolioRelationAppService {

    private final BusinessSpecialRepository specialRepository;
    private final BusinessPortfolioRepository portfolioRepository;
    private final BusinessPortfolioConverter converter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取专题下的业务组合列表
     */
    public List<BusinessPortfolioVO> getSpecialPortfolios(Long id) {
        log.info("获取专题下的业务组合列表: id={}", id);

        FeBusinessSpecialPO po = specialRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("业务专题不存在");
        }

        List<BusinessPortfolioVO> portfolios = new ArrayList<>();

        List<FeBusinessPortfolioPO> portfolioList = portfolioRepository.selectBySpecialIds(null);

        for (FeBusinessPortfolioPO portfolio : portfolioList) {
            if (portfolio.getBusinessIds() != null && !portfolio.getBusinessIds().isBlank()) {
                try {
                    List<Long> specialIds = parseLongList(portfolio.getBusinessIds());
                    if (specialIds.contains(id)) {
                        BusinessPortfolioVO vo = converter.toVO(portfolio);
                        vo.setStatus(portfolio.getEnabled() != null && portfolio.getEnabled() ? 1 : 0);
                        portfolios.add(vo);
                    }
                } catch (Exception e) {
                    log.warn("解析业务组合关联关系失败: portfolioId={}", portfolio.getId(), e);
                }
            }
        }

        return portfolios;
    }

    private List<Long> parseLongList(String str) {
        if (str == null || str.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(str, new TypeReference<List<Long>>() {});
        } catch (JsonProcessingException e) {
            log.warn("解析Long列表失败: {}", str, e);
            return new ArrayList<>();
        }
    }
}