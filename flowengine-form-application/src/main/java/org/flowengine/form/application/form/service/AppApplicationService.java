package org.flowengine.form.application.form.service;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.service.AppService;
import org.flowengine.common.core.domain.R;
import org.flowengine.form.domain.model.aggregate.App;
import org.flowengine.form.domain.model.aggregate.AppClassify;
import org.flowengine.form.domain.repository.AppClassifyRepository;
import org.flowengine.form.domain.repository.AppRecentlyUsedRepository;
import org.flowengine.form.domain.repository.AppRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 应用应用服务
 *
 * @author 陈伟华
 */
@Slf4j
@Service("formAppService")
@RequiredArgsConstructor
public class AppApplicationService implements AppService {

    private final AppRepository appRepository;
    private final AppClassifyRepository appClassifyRepository;
    // 20261118-chenweihua：常用应用改为真实点击计数（fe_app_recently_used），补齐原 TODO 实现
    private final AppRecentlyUsedRepository appRecentlyUsedRepository;

    /** 工作流模块基地址 */
    @Value("${workflow.service.url:http://localhost:8080}")
    private String workflowServiceUrl;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 根据ID列表查询应用
     */
    public List<Map<String, Object>> findByIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        List<App> apps = appRepository.findByIds(ids);
        return apps.stream().map(this::convertToMap).collect(Collectors.toList());
    }

    /**
     * 查询应用列表
     */
    public List<Map<String, Object>> findList(String appName, String appGroup,
                                              Integer appShowStatus, String order) {
        List<App> apps = appRepository.findByCondition(appName, appGroup, appShowStatus, order);
        return apps.stream().map(this::convertToMap).collect(Collectors.toList());
    }

    /**
     * 分页查询应用
     */
    public Map<String, Object> findPage(String appName, String appGroup, Integer appShowStatus,
                                          String appType, String appIndustry, Integer pageNo, Integer pageSize,
                                          String order) {
        int offset = (pageNo - 1) * pageSize;
        List<App> apps = appRepository.findPage(appName, appGroup, appShowStatus,
                appType, appIndustry, null, null, null, null, order, offset, pageSize);
        long total = appRepository.countByCondition(appName, appGroup, appShowStatus,
                appType, appIndustry, null, null, null, null);

        Map<String, Object> result = new HashMap<>();
        result.put("data", apps.stream().map(this::convertToMap).collect(Collectors.toList()));
        result.put("totalCount", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 获取带角标的应用列表
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> findSubscriptAppList(String id, String appName, String appGroup,
                                                      String source, String order, String userId) {
        List<App> apps = appRepository.findByCondition(appName, appGroup, 1, order);

        // 收集所有流程应用的busFlowId
        List<String> busFlowIds = apps.stream()
                .filter(app -> "bussProcess".equals(app.getLinkType()) && StrUtil.isNotBlank(app.getBusFlowId()))
                .map(App::getBusFlowId)
                .distinct()
                .toList();

        // 批量查询待办角标数量
        Map<String, Long> badgeCounts = new HashMap<>();
        if (CollUtil.isNotEmpty(busFlowIds) && StrUtil.isNotBlank(userId)) {
            badgeCounts = getWorkflowBadgeBatch(busFlowIds, userId);
        }

        // 设置角标数量
        for (App app : apps) {
            if ("bussProcess".equals(app.getLinkType()) && StrUtil.isNotBlank(app.getBusFlowId())) {
                app.setNum(badgeCounts.getOrDefault(app.getBusFlowId(), 0L).intValue());
            } else {
                app.setNum(0);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("data", apps.stream().map(this::convertToMap).collect(Collectors.toList()));
        result.put("totalCount", apps.size());
        return result;
    }

    /**
     * 获取批量角标数量
     */
    @SuppressWarnings("unchecked")
    public Map<String, Integer> getBatchBadgeCount(String appIds, String userId) {
        Map<String, Integer> result = new HashMap<>();
        if (StrUtil.isBlank(appIds)) {
            return result;
        }

        List<String> ids = Arrays.asList(appIds.split(","));
        if (ids.isEmpty()) {
            return result;
        }

        // 查询应用及其busFlowId
        List<App> apps = appRepository.findByIds(ids);
        Map<String, String> appIdToFlowId = new HashMap<>();
        List<String> busFlowIds = new ArrayList<>();

        for (App app : apps) {
            if ("bussProcess".equals(app.getLinkType()) && StrUtil.isNotBlank(app.getBusFlowId())) {
                appIdToFlowId.put(app.getId(), app.getBusFlowId());
                if (!busFlowIds.contains(app.getBusFlowId())) {
                    busFlowIds.add(app.getBusFlowId());
                }
            }
        }

        // 批量获取待办数量
        Map<String, Long> badgeCounts = new HashMap<>();
        if (CollUtil.isNotEmpty(busFlowIds) && StrUtil.isNotBlank(userId)) {
            badgeCounts = getWorkflowBadgeBatch(busFlowIds, userId);
        }

        // 构建结果
        for (String appId : ids) {
            String busFlowId = appIdToFlowId.get(appId);
            if (busFlowId != null) {
                result.put(appId, badgeCounts.getOrDefault(busFlowId, 0L).intValue());
            } else {
                result.put(appId, 0);
            }
        }

        return result;
    }

    /**
     * 调用工作流服务获取批量角标数量
     */
    @SuppressWarnings("unchecked")
    private Map<String, Long> getWorkflowBadgeBatch(List<String> busFlowIds, String userId) {
        Map<String, Long> result = new HashMap<>();

        if (CollUtil.isEmpty(busFlowIds)) {
            return result;
        }

        try {
            String procIds = String.join(",", busFlowIds);
            String url = workflowServiceUrl + "/workflow/badge/getBatchByProcIds?procIds=" + procIds;

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                R<Map<String, Long>> r = objectMapper.readValue(response.body(),
                        objectMapper.getTypeFactory().constructParametricType(R.class,
                                objectMapper.getTypeFactory().constructMapType(Map.class, String.class, Long.class)));

                if (r.getCode() == 200 && r.getData() != null) {
                    result.putAll(r.getData());
                }
            }
        } catch (Exception e) {
            log.warn("调用工作流角标服务失败: busFlowIds={}, userId={}", busFlowIds, userId, e);
        }

        return result;
    }

    /**
     * 获取角标列表（无角标）
     */
    public Map<String, Object> findSubscriptAppListNoSubscript(String id, String appName, String appGroup,
                                                                String source, String order) {
        List<App> apps = appRepository.findByCondition(appName, appGroup, 1, order);
        for (App app : apps) {
            app.setNum(0);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("data", apps.stream().map(this::convertToMap).collect(Collectors.toList()));
        result.put("totalCount", apps.size());
        return result;
    }

    /**
     * 获取置顶应用列表
     */
    public List<Map<String, Object>> getTopAppList(String id, String appName, String appGroup,
                                                     String source, String order) {
        List<App> apps = appRepository.findByCondition(appName, appGroup, 1, order);
        return apps.stream().map(this::convertToMap).collect(Collectors.toList());
    }

    /**
     * 保存应用
     */
    @Transactional
    public R<String> save(Map<String, Object> appData, String userId, String userName) {
        try {
            String id = (String) appData.get("id");
            boolean isNew = StrUtil.isBlank(id);

            App app;
            if (isNew) {
                app = new App();
                // 主键 id 不在此处生成：由仓储层使用 MyBatis-Plus 雪花算法生成数字 ID，
                // 以兼容数据库 bigint 类型（避免 UUID 字符串写入 bigint 列报错）
                app.setUuid(java.util.UUID.randomUUID().toString().replace("-", ""));
                app.setCreateBy(userName);
                app.setCreateTime(LocalDateTime.now());
            } else {
                app = appRepository.findById(id).orElse(null);
                if (app == null) {
                    return R.fail("应用不存在");
                }
                app.setUpdateBy(userName);
                app.setUpdateTime(LocalDateTime.now());
            }

            // 设置字段
            app.setAppName((String) appData.get("appName"));
            app.setAppNoun((String) appData.get("appNoun"));
            app.setLinkType((String) appData.get("linkType"));
            app.setLinkUrl((String) appData.get("linkUrl"));
            app.setOpenMode((String) appData.getOrDefault("openMode", "iframe"));
            app.setTableFormId((String) appData.get("tableFormId"));
            app.setDataSelectorId((String) appData.get("dataSelectorId"));
            app.setBusFlowId((String) appData.get("busFlowId"));
            app.setBusFlowStepId((String) appData.get("busFlowStepId"));
            app.setWebIcon((String) appData.get("webIcon"));
            app.setAppIcon((String) appData.get("appIcon"));
            app.setAppGroup((String) appData.get("appGroup"));
            app.setSubscriptUrl((String) appData.get("subscriptUrl"));

            Object appShowStatusObj = appData.get("appShowStatus");
            app.setAppShowStatus(appShowStatusObj != null ? ((Number) appShowStatusObj).intValue() : 1);

            Object sortNoObj = appData.get("sortNo");
            app.setSortNo(sortNoObj != null ? ((Number) sortNoObj).intValue() : 1);

            app.setMenuId((String) appData.get("menuId"));
            app.setModelId((String) appData.get("modelId"));

            // oaOpenType 前端以 Checkbox 提交 Boolean 值，此处做类型兼容转换后以字符串存储（列类型为 varchar，不可修改）
            Object oaOpenTypeObj = appData.get("oaOpenType");
            if (oaOpenTypeObj == null) {
                app.setOaOpenType(null);
            } else if (oaOpenTypeObj instanceof Boolean) {
                app.setOaOpenType(Boolean.toString((Boolean) oaOpenTypeObj));
            } else {
                app.setOaOpenType(oaOpenTypeObj.toString());
            }

            app.setAppDescription((String) appData.get("appDescription"));

            Object priceObj = appData.get("price");
            if (priceObj != null) {
                app.setPrice(new BigDecimal(priceObj.toString()));
            }

            Object isTrialObj = appData.get("isTrial");
            app.setIsTrial(isTrialObj != null ? ((Number) isTrialObj).intValue() : 1);

            Object trialDayObj = appData.get("trialDay");
            app.setTrialDay(trialDayObj != null ? ((Number) trialDayObj).intValue() : 0);

            app.setTrialVesion((String) appData.get("trialVesion"));
            app.setComputerIcon((String) appData.get("computerIcon"));
            app.setPhoneIcon((String) appData.get("phoneIcon"));
            app.setTableIcon((String) appData.get("tableIcon"));
            // 弹窗宽高：前端可能提交数字或字符串，统一转为字符串存储（列类型为 varchar）
            app.setPopUpHeight(toStr(appData.get("popUpHeight")));
            app.setPopUpWidth(toStr(appData.get("popUpWidth")));
            app.setSource((String) appData.get("source"));

            appRepository.save(app);

            return R.ok("保存成功", "保存成功");
        } catch (Exception e) {
            log.error("保存应用失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 删除应用
     */
    @Transactional
    public boolean delete(String... ids) {
        try {
            for (String id : ids) {
                if (StrUtil.isBlank(id)) {
                    continue;
                }
                appRepository.deleteById(id);
            }
            return true;
        } catch (Exception e) {
            log.error("删除应用失败", e);
            return false;
        }
    }

    /**
     * 查询最近使用的应用
     */
    @Override
    public Map<String, Object> findUsedApplication(String source, String userId) {
        // 20261118-chenweihua：常用应用 = 用户点击次数倒序（同次数按最近点击时间）。
        // source 仅记录点击来源不做过滤：常用应用要跨页面入口聚合，过滤会导致换个入口就看不到常用项
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> data = new ArrayList<>();
        if (StrUtil.isNotBlank(userId)) {
            List<String> appIds = appRecentlyUsedRepository.findByUserId(userId);
            if (CollUtil.isNotEmpty(appIds)) {
                // findByIds 是 IN 查询不保序，先建 id->应用 映射再按点击排序重排；
                // 已被删除的应用查不到，自然跳过
                Map<String, App> appMap = appRepository.findByIds(appIds).stream()
                        .collect(Collectors.toMap(App::getId, app -> app, (a, b) -> a));
                for (String appId : appIds) {
                    App app = appMap.get(appId);
                    if (app != null) {
                        data.add(convertToMap(app));
                    }
                }
            }
        }
        result.put("data", data);
        result.put("totalCount", data.size());
        return result;
    }

    /**
     * 插入最近使用应用
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void insertUsedApplication(String appId, String userId, String source) {
        // 20261118-chenweihua：一次点击一条 upsert（无则插入、有则次数+1），数据库原子累加防并发丢计数
        if (StrUtil.isBlank(appId) || StrUtil.isBlank(userId)) {
            return;
        }
        appRecentlyUsedRepository.recordClick(userId, appId, source);
    }

    /**
     * 获取应用详情
     */
    public Map<String, Object> findOne(String id) {
        if (StrUtil.isBlank(id)) {
            return new HashMap<>();
        }
        App app = appRepository.findById(id).orElse(null);
        if (app == null) {
            return new HashMap<>();
        }
        return convertToMap(app);
    }

    /**
     * 根据UUID获取应用
     */
    public Map<String, Object> findByUuid(String uuid) {
        if (StrUtil.isBlank(uuid)) {
            return new HashMap<>();
        }
        App app = appRepository.findByUuid(uuid).orElse(null);
        if (app == null) {
            return new HashMap<>();
        }
        return convertToMap(app);
    }

    @Override
    public Map<String, Integer> getBatchBadgeCount(String appIds) {
        Map<String, Integer> result = new HashMap<>();
        if (StrUtil.isBlank(appIds)) {
            return result;
        }
        return result;
    }

    /**
     * 对象安全转字符串：null 返回 null，其余返回 toString()
     */
    private String toStr(Object obj) {
        return obj == null ? null : obj.toString();
    }

    /**
     * PO转Map
     */
    private Map<String, Object> convertToMap(App app) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", app.getId());
        map.put("uuid", app.getUuid());
        map.put("appName", app.getAppName());
        map.put("appNoun", app.getAppNoun());
        map.put("source", app.getSource());
        map.put("linkType", app.getLinkType());
        map.put("linkUrl", app.getLinkUrl());
        map.put("openMode", app.getOpenMode());
        map.put("tableFormId", app.getTableFormId());
        map.put("dataSelectorId", app.getDataSelectorId());
        map.put("busFlowId", app.getBusFlowId());
        map.put("busFlowStepId", app.getBusFlowStepId());
        map.put("webIcon", app.getWebIcon());
        map.put("appIcon", app.getAppIcon());
        map.put("appGroup", app.getAppGroup());
        map.put("subscriptUrl", app.getSubscriptUrl());
        map.put("appShowStatus", app.getAppShowStatus());
        map.put("sortNo", app.getSortNo());
        map.put("menuId", app.getMenuId());
        map.put("modelId", app.getModelId());
        map.put("oaOpenType", app.getOaOpenType());
        map.put("appDescription", app.getAppDescription());
        map.put("price", app.getPrice());
        map.put("isTrial", app.getIsTrial());
        map.put("trialDay", app.getTrialDay());
        map.put("trialVesion", app.getTrialVesion());
        map.put("computerIcon", app.getComputerIcon());
        map.put("phoneIcon", app.getPhoneIcon());
        map.put("tableIcon", app.getTableIcon());
        map.put("popUpHeight", app.getPopUpHeight());
        map.put("popUpWidth", app.getPopUpWidth());
        map.put("createBy", app.getCreateBy());
        map.put("createTime", app.getCreateTime());
        map.put("updateBy", app.getUpdateBy());
        map.put("updateTime", app.getUpdateTime());
        map.put("num", app.getNum());
        return map;
    }
}
