package org.flowengine.application.business.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessPortfolioPO;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioQueryDTO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioVO;
import org.flowengine.application.business.domain.vo.PageVO;
import org.flowengine.business.domain.repository.BusinessPortfolioRepository;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.security.SecurityContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 业务组合服务实现（CRUD核心功能）
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessPortfolioAppService {

    private final BusinessPortfolioRepository portfolioRepository;
    private final BusinessPortfolioConverter converter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 查询业务组合列表
     */
    public PageVO<BusinessPortfolioVO> listPortfolios(BusinessPortfolioQueryDTO query) {
        log.info("查询业务组合列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<FeBusinessPortfolioPO> page =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(query.getPageNo(), query.getPageSize());

        FeBusinessPortfolioPO dto = converter.toPO(query);

        com.baomidou.mybatisplus.core.metadata.IPage<FeBusinessPortfolioPO> pageResult =
                portfolioRepository.selectPage(page, dto);

        List<BusinessPortfolioVO> list = pageResult.getRecords().stream()
                .map(this::convertPortfolioToVO)
                .collect(Collectors.toList());

        return PageVO.of(query.getPageNo(), query.getPageSize(), pageResult.getTotal(), list);
    }

    /**
     * 获取业务组合详情
     */
    public BusinessPortfolioVO getPortfolioDetail(Long id) {
        log.info("获取业务组合详情: id={}", id);

        FeBusinessPortfolioPO po = portfolioRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("业务组合不存在");
        }

        BusinessPortfolioVO vo = convertPortfolioToVO(po);

        if (cn.hutool.core.util.StrUtil.isNotBlank(po.getBusinessIds())) {
            List<Long> specialIds = parseLongList(po.getBusinessIds());
            if (!specialIds.isEmpty()) {
                List<FeBusinessSpecialPO> specials =
                        portfolioRepository.selectSpecialsByIds(specialIds);
                if (!specials.isEmpty()) {
                    vo.setSpecialId(specials.get(0).getId());
                    vo.setSpecialName(specials.get(0).getSpecialName());
                }
            }
        }

        return vo;
    }

    /**
     * 创建业务组合
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createPortfolio(BusinessPortfolioCreateDTO dto) {
        log.info("创建业务组合: portfolioCode={}, portfolioName={}", dto.getPortfolioCode(), dto.getPortfolioName());

        FeBusinessPortfolioPO existPo = portfolioRepository.selectByCode(dto.getPortfolioCode());
        if (existPo != null) {
            throw new BusinessException("组合编码已存在");
        }

        FeBusinessPortfolioPO po = converter.toPO(dto);
        po.setEnabled(dto.getStatus() == null || dto.getStatus() == 1);
        po.setCreateBy(SecurityContext.getCurrentUserName());
        po.setCreateTime(LocalDateTime.now());

        if (dto.getSpecialIds() != null && !dto.getSpecialIds().isEmpty()) {
            po.setBusinessIds(toJsonString(dto.getSpecialIds()));
        }

        portfolioRepository.insert(po);

        log.info("创建业务组合成功: id={}", po.getId());
        return po.getId();
    }

    /**
     * 更新业务组合
     */
    @Transactional(rollbackFor = Exception.class)
    public void updatePortfolio(BusinessPortfolioUpdateDTO dto) {
        log.info("更新业务组合: id={}", dto.getId());

        FeBusinessPortfolioPO po = portfolioRepository.selectById(dto.getId());
        if (po == null) {
            throw new BusinessException("业务组合不存在");
        }

        converter.toPO(dto, po);
        if (dto.getStatus() != null) {
            po.setEnabled(dto.getStatus() == 1);
        }
        if (dto.getSpecialIds() != null) {
            po.setBusinessIds(toJsonString(dto.getSpecialIds()));
        }
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        portfolioRepository.updateById(po);

        log.info("更新业务组合成功: id={}", dto.getId());
    }

    /**
     * 删除业务组合
     */
    @Transactional(rollbackFor = Exception.class)
    public void deletePortfolio(Long id) {
        log.info("删除业务组合: id={}", id);

        FeBusinessPortfolioPO po = portfolioRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("业务组合不存在");
        }

        portfolioRepository.deleteById(id);

        log.info("删除业务组合成功: id={}", id);
    }

    /**
     * 启用业务组合
     */
    @Transactional(rollbackFor = Exception.class)
    public void enablePortfolio(Long id) {
        log.info("启用业务组合: id={}", id);

        FeBusinessPortfolioPO po = new FeBusinessPortfolioPO();
        po.setId(id);
        po.setEnabled(true);
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        portfolioRepository.updateById(po);

        log.info("启用业务组合成功: id={}", id);
    }

    /**
     * 禁用业务组合
     */
    @Transactional(rollbackFor = Exception.class)
    public void disablePortfolio(Long id) {
        log.info("禁用业务组合: id={}", id);

        FeBusinessPortfolioPO po = new FeBusinessPortfolioPO();
        po.setId(id);
        po.setEnabled(false);
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        portfolioRepository.updateById(po);

        log.info("禁用业务组合成功: id={}", id);
    }

    /**
     * 转换组合实体为VO
     */
    BusinessPortfolioVO convertPortfolioToVO(FeBusinessPortfolioPO po) {
        BusinessPortfolioVO vo = converter.toVO(po);
        vo.setStatus(po.getEnabled() != null && po.getEnabled() ? 1 : 0);

        Integer configCount = portfolioRepository.selectConfigCount();
        vo.setConfigCount(configCount != null ? configCount : 0);

        return vo;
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

    private String toJsonString(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("对象序列化失败", e);
            return "[]";
        }
    }
}