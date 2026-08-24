package org.flowengine.application.business.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessAuditConfigPO;
import org.flowengine.application.business.domain.vo.BusinessAuditConfigCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessAuditConfigUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessAuditConfigVO;
import org.flowengine.business.domain.repository.BusinessAuditRepository;
import org.flowengine.application.business.service.BusinessAuditConverter;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.security.SecurityContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 业务审核配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessAuditAppService {

    private final BusinessAuditRepository auditRepository;
    private final BusinessAuditConverter converter;

    public BusinessAuditConfigVO getAuditConfig(Long businessId, String businessType) {
        log.info("获取审核配置: businessId={}, businessType={}", businessId, businessType);

        FeBusinessAuditConfigPO po = auditRepository.selectByBusiness(businessId, businessType);
        if (po == null) {
            return null;
        }

        return convertAuditConfigToVO(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long saveAuditConfig(BusinessAuditConfigCreateDTO dto) {
        log.info("保存审核配置: businessId={}, businessType={}", dto.getBusinessId(), dto.getBusinessType());

        FeBusinessAuditConfigPO existPo = auditRepository.selectByBusiness(dto.getBusinessId(), dto.getBusinessType());
        if (existPo != null) {
            throw new BusinessException("该业务已存在审核配置，请使用更新接口");
        }

        FeBusinessAuditConfigPO po = converter.toPO(dto);
        po.setEnabled(dto.getStatus() == null || dto.getStatus() == 1);
        po.setCreateBy(SecurityContext.getCurrentUserName());
        po.setCreateTime(LocalDateTime.now());

        auditRepository.insert(po);

        log.info("保存审核配置成功: id={}", po.getId());
        return po.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateAuditConfig(BusinessAuditConfigUpdateDTO dto) {
        log.info("更新审核配置: id={}", dto.getId());

        FeBusinessAuditConfigPO po = auditRepository.selectById(dto.getId());
        if (po == null) {
            throw new BusinessException("审核配置不存在");
        }

        converter.toPO(dto, po);
        if (dto.getStatus() != null) {
            po.setEnabled(dto.getStatus() == 1);
        }
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        auditRepository.updateById(po);

        log.info("更新审核配置成功: id={}", dto.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAuditConfig(Long id) {
        log.info("删除审核配置: id={}", id);

        FeBusinessAuditConfigPO po = auditRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("审核配置不存在");
        }

        auditRepository.deleteById(id);

        log.info("删除审核配置成功: id={}", id);
    }

    private BusinessAuditConfigVO convertAuditConfigToVO(FeBusinessAuditConfigPO po) {
        BusinessAuditConfigVO vo = converter.toVO(po);
        vo.setStatus(po.getEnabled() != null && po.getEnabled() ? 1 : 0);
        return vo;
    }
}
