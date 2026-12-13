package org.flowengine.infrastructure.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.mapper.ImMonitoringOperationMapper;
import org.flowengine.infrastructure.im.po.ImMonitoringOperationPO;
import org.flowengine.im.application.dto.MonitoringOperationDTO;
import org.flowengine.im.application.dto.MonitoringSessionDTO;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * IM监控操作领域服务
 * <p>
 * 处理监控会话的业务逻辑
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMonitoringOperationDomainService implements org.flowengine.im.domain.repository.ImMonitoringOperationPort {

    private static final String STATUS_ACTIVE = "1";
    private static final String STATUS_INACTIVE = "0";

    private final ImMonitoringOperationMapper monitoringOperationMapper;

    /**
     * 获取监控列表
     */
    public List<MonitoringSessionDTO> getMonitoringList(String userId) {
        List<ImMonitoringOperationPO> list = monitoringOperationMapper.selectByUserId(userId);
        return list.stream().map(this::toSessionDTO).collect(Collectors.toList());
    }

    /**
     * 添加监控
     */
    public MonitoringOperationDTO addMonitoring(String userId, String targetUserId) {
        int count = monitoringOperationMapper.countByUserIdAndTargetUserId(userId, targetUserId);
        if (count > 0) {
            log.warn("监控关系已存在: userId={}, targetUserId={}", userId, targetUserId);
            return MonitoringOperationDTO.fail("监控关系已存在");
        }

        ImMonitoringOperationPO po = new ImMonitoringOperationPO();
        po.setId(UUID.randomUUID().toString());
        po.setUserId(userId);
        po.setTargetUserId(targetUserId);
        po.setStatus(STATUS_ACTIVE);
        po.setCreateTime(LocalDateTime.now());
        // 本表不在 tenant.strict-tables 清单，无登录态时租户拦截器
        // 会放行不补列，不显式赋值就落进默认租户、随后按真实租户查不到自己刚写的记录。
        po.setTenantId(TenantHelper.getTenantIdOrDefault());

        monitoringOperationMapper.insert(po);
        log.info("添加监控成功: userId={}, targetUserId={}", userId, targetUserId);

        return MonitoringOperationDTO.success(userId, targetUserId, null, null);
    }

    /**
     * 移除监控
     */
    public MonitoringOperationDTO removeMonitoring(String userId, String targetUserId) {
        int count = monitoringOperationMapper.deleteByUserIdAndTargetUserId(userId, targetUserId);
        if (count > 0) {
            log.info("移除监控成功: userId={}, targetUserId={}", userId, targetUserId);
            return MonitoringOperationDTO.success(userId, targetUserId, null, null);
        }
        return MonitoringOperationDTO.fail("监控关系不存在");
    }

    /**
     * 检查是否监控
     */
    public boolean isMonitoring(String userId, String targetUserId) {
        int count = monitoringOperationMapper.countByUserIdAndTargetUserId(userId, targetUserId);
        return count > 0;
    }

    /**
     * 获取监控统计
     */
    public int getMonitoringCount(String userId) {
        List<ImMonitoringOperationPO> list = monitoringOperationMapper.selectByUserId(userId);
        return list != null ? list.size() : 0;
    }

    /**
     * 清理过期监控记录
     */
    public void cleanupExpiredMonitors() {
        LocalDateTime expireTime = LocalDateTime.now();
        int deleted = monitoringOperationMapper.deleteExpiredMonitors(expireTime);
        log.info("清理过期监控记录: deleted={}", deleted);
    }

    // ========== 第二十波 im9：按 ImMonitoringOperationPort 暴露给应用层 ==========
    // DTO 住在 flowengine-im-api（domain 反向引用会成环），故端口只暴露纯 JDK 口径：
    // 写入两法丢弃 DTO 返回值（应用层本就丢弃）、列表法只做 targetUserId 视图，
    // 三个入口均逐字委托本类既有公开方法，SQL、日志、异常口径一字未改。

    @Override
    public void persistMonitoring(String userId, String targetUserId) {
        addMonitoring(userId, targetUserId);
    }

    @Override
    public void deleteMonitoring(String userId, String targetUserId) {
        removeMonitoring(userId, targetUserId);
    }

    @Override
    public List<String> listMonitoredTargetUserIds(String userId) {
        return getMonitoringList(userId).stream()
                .map(session -> session.getTargetUserId())
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private MonitoringSessionDTO toSessionDTO(ImMonitoringOperationPO po) {
        MonitoringSessionDTO dto = new MonitoringSessionDTO();
        dto.setId(po.getId());
        dto.setUserId(po.getUserId());
        dto.setTargetUserId(po.getTargetUserId());
        dto.setTargetUserName(po.getTargetUserName());
        dto.setTargetUserAvatar(po.getTargetUserAvatar());
        dto.setStatus(po.getStatus());
        dto.setCreateTime(po.getCreateTime());
        dto.setExpireTime(po.getExpireTime());
        dto.setRemark(po.getRemark());
        return dto;
    }
}
