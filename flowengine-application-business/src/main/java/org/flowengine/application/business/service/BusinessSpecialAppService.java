package org.flowengine.application.business.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.flowengine.application.business.domain.vo.BusinessSpecialCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessSpecialQueryDTO;
import org.flowengine.application.business.domain.vo.BusinessSpecialUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessSpecialVO;
import org.flowengine.application.business.domain.vo.PageVO;
import org.flowengine.business.domain.repository.BusinessSpecialRepository;
import org.flowengine.business.domain.repository.BusinessPortfolioRepository;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.security.SecurityContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 业务专题服务实现（CRUD核心功能）
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessSpecialAppService {

    private final BusinessSpecialRepository specialRepository;
    private final BusinessPortfolioRepository portfolioRepository;
    private final BusinessSpecialConverter converter;

    /**
     * 查询专题列表
     */
    public PageVO<BusinessSpecialVO> listSpecials(BusinessSpecialQueryDTO query) {
        log.info("查询专题列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        Page<FeBusinessSpecialPO> page = new Page<>(query.getPageNo(), query.getPageSize());

        FeBusinessSpecialPO dto = converter.toPO(query);

        IPage<FeBusinessSpecialPO> pageResult = specialRepository.selectPage(page, dto);

        List<BusinessSpecialVO> list = pageResult.getRecords().stream()
                .map(this::convertSpecialToVO)
                .collect(Collectors.toList());

        return PageVO.of(query.getPageNo(), query.getPageSize(), pageResult.getTotal(), list);
    }

    /**
     * 获取专题详情
     */
    public BusinessSpecialVO getSpecialDetail(Long id) {
        log.info("获取专题详情: id={}", id);

        FeBusinessSpecialPO po = specialRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("业务专题不存在");
        }

        BusinessSpecialVO vo = convertSpecialToVO(po);

        if (cn.hutool.core.util.StrUtil.isNotBlank(po.getBusinessConfig())) {
            try {
                vo.setBusinessConfig(parseObject(po.getBusinessConfig(), Map.class));
            } catch (Exception e) {
                log.warn("解析业务配置失败: id={}", id, e);
            }
        }

        return vo;
    }

    /**
     * 创建专题
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createSpecial(BusinessSpecialCreateDTO dto) {
        log.info("创建专题: specialCode={}, specialName={}", dto.getSpecialCode(), dto.getSpecialName());

        FeBusinessSpecialPO existPo = specialRepository.selectByCode(dto.getSpecialCode());
        if (existPo != null) {
            throw new BusinessException("专题编码已存在");
        }

        FeBusinessSpecialPO po = converter.toPO(dto);
        po.setEnabled(dto.getStatus() == null || dto.getStatus() == 1);
        po.setRequireLogin(dto.getRequireLogin() != null && dto.getRequireLogin() == 1);
        po.setCreateBy(SecurityContext.getCurrentUserName());
        po.setCreateTime(LocalDateTime.now());

        specialRepository.insert(po);

        log.info("创建专题成功: id={}", po.getId());
        return po.getId();
    }

    /**
     * 更新专题
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateSpecial(BusinessSpecialUpdateDTO dto) {
        log.info("更新专题: id={}", dto.getId());

        FeBusinessSpecialPO po = specialRepository.selectById(dto.getId());
        if (po == null) {
            throw new BusinessException("业务专题不存在");
        }

        converter.toPO(dto, po);
        if (dto.getStatus() != null) {
            po.setEnabled(dto.getStatus() == 1);
        }
        if (dto.getRequireLogin() != null) {
            po.setRequireLogin(dto.getRequireLogin() == 1);
        }
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        specialRepository.updateById(po);

        log.info("更新专题成功: id={}", dto.getId());
    }

    /**
     * 删除专题
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteSpecial(Long id) {
        log.info("删除专题: id={}", id);

        FeBusinessSpecialPO po = specialRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("业务专题不存在");
        }

        specialRepository.deleteById(id);

        log.info("删除专题成功: id={}", id);
    }

    /**
     * 启用专题
     */
    @Transactional(rollbackFor = Exception.class)
    public void enableSpecial(Long id) {
        log.info("启用专题: id={}", id);

        FeBusinessSpecialPO po = new FeBusinessSpecialPO();
        po.setId(id);
        po.setEnabled(true);
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        specialRepository.updateById(po);

        log.info("启用专题成功: id={}", id);
    }

    /**
     * 禁用专题
     */
    @Transactional(rollbackFor = Exception.class)
    public void disableSpecial(Long id) {
        log.info("禁用专题: id={}", id);

        FeBusinessSpecialPO po = new FeBusinessSpecialPO();
        po.setId(id);
        po.setEnabled(false);
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        specialRepository.updateById(po);

        log.info("禁用专题成功: id={}", id);
    }

    /**
     * 获取专题选择列表
     */
    public List<BusinessSpecialVO> getSelectList() {
        log.info("获取专题选择列表");

        List<FeBusinessSpecialPO> list = specialRepository.selectAllEnabled();

        return list.stream()
                .map(po -> {
                    BusinessSpecialVO vo = converter.toVO(po);
                    vo.setStatus(po.getEnabled() != null && po.getEnabled() ? 1 : 0);
                    return vo;
                })
                .collect(Collectors.toList());
    }

    /**
     * 转换专题实体为VO
     */
    BusinessSpecialVO convertSpecialToVO(FeBusinessSpecialPO po) {
        BusinessSpecialVO vo = converter.toVO(po);
        vo.setStatus(po.getEnabled() != null && po.getEnabled() ? 1 : 0);
        vo.setRequireLogin(po.getRequireLogin() != null && po.getRequireLogin() ? 1 : 0);

        Integer portfolioCount = portfolioRepository.selectCountBySpecialId(po.getId());
        vo.setPortfolioCount(portfolioCount != null ? portfolioCount : 0);

        return vo;
    }

    private <T> T parseObject(String json, Class<T> clazz) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            log.warn("解析JSON对象失败: {}", json, e);
            throw new ServiceException("解析JSON失败");
        }
    }
}