package org.flowengine.application.business.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessConfigPO;
import org.flowengine.business.domain.repository.BusinessConfigRepository;
import org.flowengine.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 业务配置导入导出服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessConfigImportExportAppService {

    private final BusinessConfigRepository configRepository;
    private final BusinessConfigAppService configAppService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 导出配置
     */
    public String exportConfig(Long id) {
        log.info("导出配置: id={}", id);

        FeBusinessConfigPO po = configRepository.selectConfigById(id);
        if (po == null) {
            throw new BusinessException("业务配置不存在");
        }
        if (po.getExportable() != null && !po.getExportable()) {
            throw new BusinessException("该配置不允许导出");
        }

        Map<String, Object> exportData = objectMapper.convertValue(po, Map.class);
        return toJsonString(exportData);
    }

    /**
     * 导入配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void importConfig(MultipartFile file, Boolean overwrite) {
        log.info("导入配置: fileName={}, overwrite={}", file.getOriginalFilename(), overwrite);

        log.info("导入配置功能待实现");
    }

    private String toJsonString(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("对象序列化失败", e);
            return "{}";
        }
    }
}