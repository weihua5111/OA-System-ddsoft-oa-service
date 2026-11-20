package org.flowengine.indicator.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndHealth;
import org.flowengine.indicator.domain.model.IndOrg;
import org.flowengine.indicator.domain.model.IndOrgFlat;
import org.flowengine.indicator.domain.model.IndUnitConversion;
import org.flowengine.indicator.domain.repository.IndOrgRepository;
import org.flowengine.indicator.domain.repository.IndRealtimeChannelHealth;
import org.flowengine.indicator.domain.repository.IndUnitConversionRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 元数据读应用服务（B1：组织树 / 健康检查；B2：单位换算）。只注入 Repository 端口。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MetaQueryService {

    private final IndOrgRepository orgRepository;
    private final IndUnitConversionRepository unitConversionRepository;
    private final IndCacheSupport cacheSupport;
    private final IndRealtimeChannelHealth realtimeChannel;

    /** 组织树（契约 orgs：Org[]）。平铺行装配为树，叶子不带 children 键 */
    public List<IndOrg> orgs() {
        List<IndOrgFlat> flats = orgRepository.findAll();
        Map<String, IndOrg> byId = new HashMap<>();
        for (IndOrgFlat flat : flats) {
            IndOrg org = new IndOrg();
            org.setId(flat.getId());
            org.setName(flat.getName());
            org.setLevel(flat.getLevel());
            byId.put(flat.getId(), org);
        }
        List<IndOrg> roots = new ArrayList<>();
        for (IndOrgFlat flat : flats) {
            IndOrg org = byId.get(flat.getId());
            IndOrg parent = StringUtils.isNotBlank(flat.getParentId()) ? byId.get(flat.getParentId()) : null;
            if (parent == null) {
                roots.add(org);
            } else {
                if (org.getChildren() == null) {
                    org.setChildren(new ArrayList<>());
                }
                org.getChildren().add(org);
            }
        }
        return roots;
    }

    /**
     * 健康检查（契约 health：HealthInfo）。time 用 ISO-8601，与演示态 toISOString 一致。
     * 20261115-chenweihua 按任务书 §7.5 覆盖三依赖：数据库/缓存/实时通道。
     * 任一不可达抛 503（ok=false 不得返回 200），模块 advice 映真实 5xx，
     * 前端 DS.testConnection catch 即判接口态不可连；健康时 ok=true（200）并附各依赖状态。
     */
    public IndHealth health() {
        IndHealth health = new IndHealth();
        health.setService("indicator-monitor");
        health.setTime(Instant.now().toString());
        // 数据库探针：复用已注入的全局配置仓储，轻量且不引入新依赖。
        // 20261115-chenweihua TenantHelper.dynamic 显式默认租户——探针无登录态（@SaIgnore），
        // 不显式指定时租户处理器回落并打 WARN，每次探活刷屏（与 SSE 广播线程同一手法）
        try {
            TenantHelper.dynamic(TenantConstants.DEFAULT_TENANT_ID, () -> unitConversionRepository.findAll());
            health.setDb("ok");
        } catch (Exception e) {
            log.warn("[指标监测] 健康检查数据库不可达：{}", e.getMessage());
            throw new ServiceException("健康检查失败：数据库不可达", 503);
        }
        // 缓存探针：写-读-删往返（IndCacheSupport.probe），Redis 不可用返回 false
        if (!cacheSupport.probe()) {
            log.warn("[指标监测] 健康检查缓存不可达");
            throw new ServiceException("健康检查失败：缓存不可达", 503);
        }
        health.setCache("ok");
        // 实时通道探针：SSE 广播调度器存活即健康；在线连接数仅观测，0 连接不代表故障
        if (!realtimeChannel.isHealthy()) {
            log.warn("[指标监测] 健康检查实时通道已停机");
            throw new ServiceException("健康检查失败：实时通道已停机", 503);
        }
        health.setRealtimeConnections(realtimeChannel.activeConnections());
        health.setOk(true);
        return health;
    }

    /** 单位换算表（契约 unitConversions：UnitConversion[]）。全局配置，全量返回 */
    public List<IndUnitConversion> unitConversions() {
        return unitConversionRepository.findAll();
    }
}