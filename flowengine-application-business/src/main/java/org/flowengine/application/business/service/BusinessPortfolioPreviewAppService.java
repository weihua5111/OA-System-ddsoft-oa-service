package org.flowengine.application.business.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessConfigPO;
import org.flowengine.business.domain.po.FeBusinessPortfolioPO;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.flowengine.application.business.domain.vo.BusinessConfigVO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioPreviewVO;
import org.flowengine.application.business.domain.vo.BusinessSpecialVO;
import org.flowengine.business.domain.repository.BusinessPortfolioRepository;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.security.SecurityContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 业务组合预览与配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessPortfolioPreviewAppService {

    private final BusinessPortfolioRepository portfolioRepository;
    private final BusinessPortfolioConverter converter;
    private final BusinessConfigConverter configConverter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 预览业务组合
     */
    public BusinessPortfolioPreviewVO previewPortfolio(Long id) {
        log.info("预览业务组合: id={}", id);

        FeBusinessPortfolioPO po = portfolioRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("业务组合不存在");
        }

        BusinessPortfolioPreviewVO preview = new BusinessPortfolioPreviewVO();
        preview.setId(po.getId());
        preview.setPortfolioCode(po.getPortfolioCode());
        preview.setPortfolioName(po.getPortfolioName());
        preview.setIcon(po.getPreviewImage());
        preview.setDescription(po.getDescription());

        if (cn.hutool.core.util.StrUtil.isNotBlank(po.getBusinessIds())) {
            List<Long> specialIds = parseLongList(po.getBusinessIds());
            if (!specialIds.isEmpty()) {
                FeBusinessSpecialPO special = portfolioRepository.selectSpecialById(specialIds.get(0));
                if (special != null) {
                    BusinessSpecialVO specialVO = converter.toSpecialVO(special);
                    preview.setSpecial(specialVO);
                }
            }
        }

        List<BusinessConfigVO> configs = getPortfolioConfigsInternal(id);
        preview.setConfigs(configs);

        BusinessPortfolioPreviewVO.PreviewStatsVO stats = new BusinessPortfolioPreviewVO.PreviewStatsVO();
        stats.setConfigTotal(configs.size());
        stats.setConfigEnabled((int) configs.stream().filter(c -> c.getStatus() == 1).count());
        stats.setConfigDisabled((int) configs.stream().filter(c -> c.getStatus() == 0).count());
        preview.setStats(stats);

        return preview;
    }

    /**
     * 获取业务组合配置列表
     */
    public List<BusinessConfigVO> getPortfolioConfigs(Long id) {
        log.info("获取业务组合配置列表: id={}", id);

        FeBusinessPortfolioPO po = portfolioRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("业务组合不存在");
        }

        return getPortfolioConfigsInternal(id);
    }

    /**
     * 为业务组合分配配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void assignConfigs(Long id, List<Long> configIds) {
        log.info("为业务组合分配配置: id={}, configIds={}", id, configIds);

        FeBusinessPortfolioPO po = portfolioRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("业务组合不存在");
        }

        po.setBusinessIds(toJsonString(configIds));
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(java.time.LocalDateTime.now());

        portfolioRepository.updateById(po);

        log.info("分配配置成功: id={}", id);
    }

    private List<BusinessConfigVO> getPortfolioConfigsInternal(Long id) {
        List<BusinessConfigVO> configs = new ArrayList<>();

        List<FeBusinessConfigPO> configList = portfolioRepository.selectConfigsByEnabled();

        for (FeBusinessConfigPO config : configList) {
            BusinessConfigVO vo = configConverter.toConfigVO(config);
            vo.setStatus(config.getEnabled() != null && config.getEnabled() ? 1 : 0);
            configs.add(vo);
        }

        return configs;
    }

    private List<Long> parseLongList(String str) {
        if (str == null || str.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(str, new com.fasterxml.jackson.core.type.TypeReference<List<Long>>() {});
        } catch (JsonProcessingException e) {
            log.warn("解析Long列表失败: {}", str, e);
            return new ArrayList<>();
        }
    }

    private String toJsonString(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("对象序列化失败", e);
            return "[]";
        }
    }
}