package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.portal.dto.DesktopConfigDTO;
import org.flowengine.workflow.infrastructure.portal.mapper.DesktopConfigMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.DesktopConfigPO;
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

    private final DesktopConfigMapper configMapper;

    // 配置类型常量
    public static final int TYPE_SHORTCUT = 1;
    public static final int TYPE_LAYOUT = 2;
    public static final int TYPE_THEME = 3;

    /**
     * 获取用户指定类型的配置列表
     */
    public List<DesktopConfigDTO> getConfigs(String userId, Integer configType) {
        log.info("获取桌面配置: userId={}, configType={}", userId, configType);
        return configMapper.selectByUserIdAndType(userId, configType).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取用户默认配置
     */
    public DesktopConfigDTO getDefaultConfig(String userId, Integer configType) {
        log.info("获取默认配置: userId={}, configType={}", userId, configType);
        DesktopConfigPO po = configMapper.selectDefaultByUserIdAndType(userId, configType);
        return po != null ? toDTO(po) : null;
    }

    /**
     * 获取公共配置
     */
    public List<DesktopConfigDTO> getPublicConfigs(Integer configType) {
        log.info("获取公共配置: configType={}", configType);
        return configMapper.selectPublicByType(configType).stream()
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
            configMapper.clearDefaultByUserIdAndType(dto.getUserId(), dto.getConfigType());
        }

        if (dto.getId() != null) {
            // 更新
            DesktopConfigPO po = configMapper.selectByIdAndUserId(dto.getId(), dto.getUserId());
            if (po == null) {
                throw new IllegalArgumentException("配置不存在或无权修改: " + dto.getId());
            }
            po.setConfigName(dto.getConfigName());
            po.setConfigData(dto.getConfigData());
            po.setIsDefault(dto.getIsDefault() != null ? dto.getIsDefault() : 0);
            po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
            po.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
            po.setUpdateBy(operator);
            po.setUpdateTime(LocalDateTime.now());
            configMapper.updateById(po);
            return po.getId();
        } else {
            // 新增
            DesktopConfigPO po = new DesktopConfigPO();
            po.setUserId(dto.getUserId());
            po.setConfigType(dto.getConfigType());
            po.setConfigName(dto.getConfigName());
            po.setConfigData(dto.getConfigData());
            po.setIsDefault(dto.getIsDefault() != null ? dto.getIsDefault() : 0);
            po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
            po.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
            po.setCreateBy(operator);
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateBy(operator);
            po.setUpdateTime(LocalDateTime.now());
            configMapper.insert(po);
            return po.getId();
        }
    }

    /**
     * 删除配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(Long id, String userId) {
        log.info("删除桌面配置: id={}, userId={}", id, userId);
        DesktopConfigPO po = configMapper.selectByIdAndUserId(id, userId);
        if (po == null) {
            throw new IllegalArgumentException("配置不存在或无权删除: " + id);
        }
        configMapper.deleteById(id);
    }

    /**
     * 设置默认配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long id, String userId, Integer configType) {
        log.info("设置默认配置: id={}, userId={}, type={}", id, userId, configType);
        configMapper.clearDefaultByUserIdAndType(userId, configType);
        DesktopConfigPO po = configMapper.selectByIdAndUserId(id, userId);
        if (po == null) {
            throw new IllegalArgumentException("配置不存在: " + id);
        }
        po.setIsDefault(1);
        po.setUpdateTime(LocalDateTime.now());
        configMapper.updateById(po);
    }

    /**
     * PO -> DTO 转换
     */
    private DesktopConfigDTO toDTO(DesktopConfigPO po) {
        return DesktopConfigDTO.builder()
            .id(po.getId())
            .userId(po.getUserId())
            .configType(po.getConfigType())
            .configName(po.getConfigName())
            .configData(po.getConfigData())
            .isDefault(po.getIsDefault())
            .sortOrder(po.getSortOrder())
            .status(po.getStatus())
            .createBy(po.getCreateBy())
            .createTime(po.getCreateTime())
            .updateBy(po.getUpdateBy())
            .updateTime(po.getUpdateTime())
            .build();
    }
}
