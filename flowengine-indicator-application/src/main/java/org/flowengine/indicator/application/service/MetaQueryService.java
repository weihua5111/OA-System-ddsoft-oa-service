package org.flowengine.indicator.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.indicator.domain.model.IndHealth;
import org.flowengine.indicator.domain.model.IndOrg;
import org.flowengine.indicator.domain.model.IndOrgFlat;
import org.flowengine.indicator.domain.model.IndUnitConversion;
import org.flowengine.indicator.domain.repository.IndOrgRepository;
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
                if (parent.getChildren() == null) {
                    parent.setChildren(new ArrayList<>());
                }
                parent.getChildren().add(org);
            }
        }
        return roots;
    }

    /** 健康检查（契约 health：HealthInfo）。time 用 ISO-8601，与演示态 toISOString 一致 */
    public IndHealth health() {
        IndHealth health = new IndHealth();
        health.setOk(true);
        health.setService("indicator-monitor");
        health.setTime(Instant.now().toString());
        return health;
    }

    /** 单位换算表（契约 unitConversions：UnitConversion[]）。全局配置，全量返回 */
    public List<IndUnitConversion> unitConversions() {
        return unitConversionRepository.findAll();
    }
}