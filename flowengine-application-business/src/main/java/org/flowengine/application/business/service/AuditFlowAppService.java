package org.flowengine.application.business.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessAuditConfigPO;
import org.flowengine.business.domain.repository.BusinessAuditRepository;
import org.flowengine.application.business.domain.vo.BusinessAuditFlowCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessAuditFlowUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessAuditFlowVO;
import org.flowengine.application.business.domain.vo.BusinessAuditHistoryVO;
import org.flowengine.application.business.domain.vo.DictDTO;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.security.SecurityContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 审核流程服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditFlowAppService {

    private final BusinessAuditRepository auditRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public BusinessAuditFlowVO getAuditFlow(Long businessId, String businessType) {
        log.info("获取审核流程: businessId={}, businessType={}", businessId, businessType);

        FeBusinessAuditConfigPO po = auditRepository.selectByBusiness(businessId, businessType);
        if (po == null) {
            return null;
        }

        BusinessAuditFlowVO flow = new BusinessAuditFlowVO();
        flow.setId(po.getId());
        flow.setBusinessId(po.getBusinessId());
        flow.setBusinessType(po.getBusinessType());
        flow.setAuditType(po.getAuditType());
        flow.setFlowDefinitionId(po.getFlowDefinitionId());
        flow.setStatus(po.getEnabled() != null && po.getEnabled() ? 1 : 0);

        if (po.getAuditConfig() != null) {
            try {
                BusinessAuditFlowVO tempFlow = parseObject(po.getAuditConfig(), BusinessAuditFlowVO.class);
                if (tempFlow != null) {
                    flow.setProcessKey(tempFlow.getProcessKey());
                    flow.setProcessName(tempFlow.getProcessName());
                    flow.setProcessVersion(tempFlow.getProcessVersion());
                    flow.setNodeConfig(tempFlow.getNodeConfig());
                }
            } catch (Exception e) {
                log.warn("解析审核流程配置失败: id={}", po.getId(), e);
            }
        }

        flow.setCreateBy(po.getCreateBy());
        flow.setCreateTime(po.getCreateTime());
        flow.setUpdateBy(po.getUpdateBy());
        flow.setUpdateTime(po.getUpdateTime());

        return flow;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long saveAuditFlow(BusinessAuditFlowCreateDTO dto) {
        log.info("保存审核流程: businessId={}, businessType={}", dto.getBusinessId(), dto.getBusinessType());

        FeBusinessAuditConfigPO existPo = auditRepository.selectByBusiness(dto.getBusinessId(), dto.getBusinessType());
        if (existPo != null) {
            throw new BusinessException("该业务已存在审核流程配置，请使用更新接口");
        }

        FeBusinessAuditConfigPO po = new FeBusinessAuditConfigPO();
        po.setBusinessId(dto.getBusinessId());
        po.setBusinessType(dto.getBusinessType());
        po.setAuditType(dto.getAuditType());
        po.setFlowDefinitionId(dto.getFlowDefinitionId());
        po.setEnabled(true);
        po.setAuditConfig(toJsonString(dto));
        po.setCreateBy(SecurityContext.getCurrentUserName());
        po.setCreateTime(LocalDateTime.now());

        auditRepository.insert(po);

        log.info("保存审核流程成功: id={}", po.getId());
        return po.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateAuditFlow(BusinessAuditFlowUpdateDTO dto) {
        log.info("更新审核流程: id={}", dto.getId());

        FeBusinessAuditConfigPO po = auditRepository.selectById(dto.getId());
        if (po == null) {
            throw new BusinessException("审核流程不存在");
        }

        if (dto.getBusinessId() != null) {
            po.setBusinessId(dto.getBusinessId());
        }
        if (dto.getBusinessType() != null) {
            po.setBusinessType(dto.getBusinessType());
        }
        if (dto.getAuditType() != null) {
            po.setAuditType(dto.getAuditType());
        }
        if (dto.getFlowDefinitionId() != null) {
            po.setFlowDefinitionId(dto.getFlowDefinitionId());
        }
        if (dto.getNodeConfig() != null) {
            po.setAuditConfig(dto.getNodeConfig());
        }
        if (dto.getStatus() != null) {
            po.setEnabled(dto.getStatus() == 1);
        }

        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        auditRepository.updateById(po);

        log.info("更新审核流程成功: id={}", dto.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void enableAuditFlow(Long id) {
        log.info("启用审核流程: id={}", id);

        FeBusinessAuditConfigPO po = auditRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("审核流程不存在");
        }

        po.setEnabled(true);
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        auditRepository.updateById(po);

        log.info("启用审核流程成功: id={}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void disableAuditFlow(Long id) {
        log.info("禁用审核流程: id={}", id);

        FeBusinessAuditConfigPO po = auditRepository.selectById(id);
        if (po == null) {
            throw new BusinessException("审核流程不存在");
        }

        po.setEnabled(false);
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(LocalDateTime.now());

        auditRepository.updateById(po);

        log.info("禁用审核流程成功: id={}", id);
    }

    public List<BusinessAuditHistoryVO> getAuditHistory(Long businessId) {
        log.info("获取审核历史: businessId={}", businessId);

        List<BusinessAuditHistoryVO> history = new ArrayList<>();

        FeBusinessAuditConfigPO po = auditRepository.selectByBusiness(businessId, null);
        if (po != null && po.getAuditConfig() != null) {
            try {
                BusinessAuditFlowVO flow = parseObject(po.getAuditConfig(), BusinessAuditFlowVO.class);
                if (flow != null && flow.getProcessName() != null) {
                    BusinessAuditHistoryVO item = new BusinessAuditHistoryVO();
                    item.setId(po.getId());
                    item.setBusinessId(businessId);
                    item.setBusinessType(po.getBusinessType());
                    item.setNodeName(flow.getProcessName());
                    item.setAuditStatus("active");
                    item.setAuditResult("进行中");
                    item.setAuditTime(po.getUpdateTime() != null ? po.getUpdateTime() : po.getCreateTime());
                    item.setAuditorId(1L);
                    item.setAuditorName(po.getUpdateBy() != null ? po.getUpdateBy() : po.getCreateBy());
                    history.add(item);
                }
            } catch (Exception e) {
                log.warn("解析审核历史失败: businessId={}", businessId, e);
            }
        }

        return history;
    }

    public List<DictDTO> getAuditTypeDict() {
        List<DictDTO> dict = new ArrayList<>();

        for (String[] pair : List.of(
                new String[]{"自动审核", "1"},
                new String[]{"人工审核", "2"},
                new String[]{"混合审核", "3"}
        )) {
            DictDTO item = new DictDTO();
            item.setLabel(pair[0]);
            item.setValue(pair[1]);
            item.setCode("audit_type");
            dict.add(item);
        }

        return dict;
    }

    private <T> T parseObject(String json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            log.warn("解析JSON对象失败: {}", json, e);
            throw new ServiceException("解析JSON失败");
        }
    }

    private String toJsonString(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("对象序列化失败", e);
            return "{}";
        }
    }
}
