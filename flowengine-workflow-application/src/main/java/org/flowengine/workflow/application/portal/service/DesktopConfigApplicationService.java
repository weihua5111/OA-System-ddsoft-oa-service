package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.portal.dto.DesktopConfigDTO;
import org.flowengine.workflow.domain.model.portal.DesktopConfig;
import org.flowengine.workflow.domain.repository.DesktopConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 桌面配置应用服务
 */
@Service
@RequiredArgsConstructor
public class DesktopConfigApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DesktopConfigApplicationService.class);

    private final DesktopConfigRepository configRepository;

    // 配置类型常量
    public static final int TYPE_SHORTCUT = 1;
    public static final int TYPE_LAYOUT = 2;
    public static final int TYPE_THEME = 3;

    /**
     * 获取用户指定类型的配置列表
     */
    public List<DesktopConfigDTO> getConfigs(String userId, Integer configType) {
        log.info("获取桌面配置: userId={}, configType={}", userId, configType);
        return configRepository.findByUserIdAndType(userId, configType).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取用户默认配置
     */
    public DesktopConfigDTO getDefaultConfig(String userId, Integer configType) {
        log.info("获取默认配置: userId={}, configType={}", userId, configType);
        DesktopConfig config = configRepository.findDefaultByUserIdAndType(userId, configType).orElse(null);
        return config != null ? toDTO(config) : null;
    }

    /**
     * 获取公共配置
     */
    public List<DesktopConfigDTO> getPublicConfigs(Integer configType) {
        log.info("获取公共配置: configType={}", configType);
        return configRepository.findPublicByType(configType).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 保存配置（新增或更新）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveConfig(DesktopConfigDTO dto, String operator) {
        log.info("保存桌面配置: name={}, type={}, operator={}", dto.getConfigName(), dto.getConfigType(), operator);

        // 如果设置为默认，先清除其他默认
        if (dto.getIsDefault() != null && dto.getIsDefault() == 1) {
            configRepository.clearDefaultByUserIdAndType(dto.getUserId(), dto.getConfigType());
        }

        if (dto.getId() != null) {
            // 更新
            DesktopConfig config = configRepository.findByIdAndUserId(dto.getId(), dto.getUserId()).orElse(null);
            if (config == null) {
                throw new IllegalArgumentException("配置不存在或无权修改: " + dto.getId());
            }
            config.setConfigName(dto.getConfigName());
            config.setConfigData(dto.getConfigData());
            config.setIsDefault(dto.getIsDefault() != null ? dto.getIsDefault() : 0);
            config.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
            config.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
            config.setUpdateBy(operator);
            config.setUpdateTime(LocalDateTime.now());
            configRepository.updateById(config);
            return config.getId();
        } else {
            // 新增
            DesktopConfig config = new DesktopConfig();
            config.setUserId(dto.getUserId());
            config.setConfigType(dto.getConfigType());
            config.setConfigName(dto.getConfigName());
            config.setConfigData(dto.getConfigData());
            config.setIsDefault(dto.getIsDefault() != null ? dto.getIsDefault() : 0);
            config.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
            config.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
            config.setCreateBy(operator);
            config.setCreateTime(LocalDateTime.now());
            config.setUpdateBy(operator);
            config.setUpdateTime(LocalDateTime.now());
            // 20261013-A0-2 端口返回"insert 后含回填 id"的领域模型，id 在这里取
            return configRepository.insert(config).getId();
        }
    }

    /**
     * 删除配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(Long id, String userId) {
        log.info("删除桌面配置: id={}, userId={}", id, userId);
        DesktopConfig config = configRepository.findByIdAndUserId(id, userId).orElse(null);
        if (config == null) {
            throw new IllegalArgumentException("配置不存在或无权删除: " + id);
        }
        configRepository.deleteById(id);
    }

    /**
     * 设置默认配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long id, String userId, Integer configType) {
        log.info("设置默认配置: id={}, userId={}, type={}", id, userId, configType);
        configRepository.clearDefaultByUserIdAndType(userId, configType);
        DesktopConfig config = configRepository.findByIdAndUserId(id, userId).orElse(null);
        if (config == null) {
            throw new IllegalArgumentException("配置不存在: " + id);
        }
        config.setIsDefault(1);
        config.setUpdateTime(LocalDateTime.now());
        configRepository.updateById(config);
    }

    /**
     * 领域模型 -> DTO 转换
     */
    private DesktopConfigDTO toDTO(DesktopConfig config) {
        return DesktopConfigDTO.builder()
            .id(config.getId())
            .userId(config.getUserId())
            .configType(config.getConfigType())
            .configName(config.getConfigName())
            .configData(config.getConfigData())
            .isDefault(config.getIsDefault())
            .sortOrder(config.getSortOrder())
            .status(config.getStatus())
            .createBy(config.getCreateBy())
            .createTime(config.getCreateTime())
            .updateBy(config.getUpdateBy())
            .updateTime(config.getUpdateTime())
            .build();
    }
}
