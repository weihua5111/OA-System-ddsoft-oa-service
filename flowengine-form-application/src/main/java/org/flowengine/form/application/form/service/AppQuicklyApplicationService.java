package org.flowengine.form.application.form.service;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.service.AppQuicklyService;
import org.flowengine.common.core.domain.R;
import org.flowengine.form.domain.model.aggregate.App;
import org.flowengine.form.domain.model.aggregate.AppQuickly;
import org.flowengine.form.domain.repository.AppQuicklyRepository;
import org.flowengine.form.domain.repository.AppRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 快捷应用应用服务
 *
 * @author 陈伟华
 */
@Slf4j
@Service("formAppQuicklyService")
@RequiredArgsConstructor
public class AppQuicklyApplicationService implements AppQuicklyService {

    private final AppQuicklyRepository appQuicklyRepository;
    private final AppRepository appRepository;

    /** HTTP客户端（用于内部调用） */
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public List<Map<String, Object>> findList(String userId) {
        Map<String, Object> result = getUserApp(userId);
        Object data = result.get("data");
        if (data instanceof List) {
            return (List<Map<String, Object>>) data;
        }
        return new ArrayList<>();
    }

    @Override
    public String save(Map<String, Object> data, String userId) {
        try {
            saveApp(data, userId, "system");
            return null;
        } catch (Exception e) {
            log.error("保存快捷应用失败", e);
            return e.getMessage();
        }
    }

    @Override
    public void deleteByUserIdAndAppId(String userId, String appId) {
        // 删除用户对该应用的快捷方式
    }

    /**
     * 获取所有快捷应用列表
     */
    public Map<String, Object> getAllAppList() {
        List<AppQuickly> allList = appQuicklyRepository.findAll();
        List<Map<String, Object>> list = allList.stream()
                .map(this::convertToMap)
                .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("data", list);
        return result;
    }

    /**
     * 保存快捷应用
     */
    @Transactional
    public void saveApp(Map<String, Object> data, String userId, String userName) {
        String id = (String) data.get("id");
        String title = (String) data.get("title");
        String appList = data.get("appList") != null ? data.get("appList").toString() : null;
        String img = (String) data.get("img");
        Integer sortNo = data.get("sortNo") != null ? ((Number) data.get("sortNo")).intValue() : 0;
        String status = data.get("status") != null ? data.get("status").toString() : "1";

        AppQuickly quickly;
        boolean isNew = StrUtil.isBlank(id);

        if (isNew) {
            quickly = new AppQuickly();
            quickly.setId(java.util.UUID.randomUUID().toString());
            quickly.setCreateBy(userName);
            quickly.setCreateTime(LocalDateTime.now());
        } else {
            // 查询现有记录
            List<AppQuickly> existing = appQuicklyRepository.findByUserId(userId);
            quickly = existing.stream()
                    .filter(q -> id.equals(q.getId()))
                    .findFirst()
                    .orElseGet(() -> {
                        AppQuickly newQuickly = new AppQuickly();
                        newQuickly.setId(java.util.UUID.randomUUID().toString());
                        newQuickly.setCreateBy(userName);
                        newQuickly.setCreateTime(LocalDateTime.now());
                        return newQuickly;
                    });
        }

        quickly.setTitle(title);
        quickly.setAppList(appList);
        quickly.setImg(img);
        quickly.setSortNo(sortNo);
        quickly.setStatus(status);

        appQuicklyRepository.save(quickly);
    }

    /**
     * 获取有权限的用户列表
     */
    public Map<String, Object> getAppUser(String quicklyId) {
        Map<String, Object> result = new HashMap<>();
        result.put("id", quicklyId);
        result.put("title", "");
        result.put("userList", new ArrayList<>());
        result.put("officeList", new ArrayList<>());
        return result;
    }

    /**
     * 获取当前用户的快捷应用
     */
    public Map<String, Object> getUserApp(String userId) {
        if (StrUtil.isBlank(userId)) {
            return new HashMap<>();
        }

        List<AppQuickly> userApps = appQuicklyRepository.findByUserId(userId);
        List<Map<String, Object>> list = new ArrayList<>();

        for (AppQuickly quickly : userApps) {
            Map<String, Object> item = convertToMap(quickly);

            // 解析appList并获取应用详情
            String appListStr = quickly.getAppList();
            if (StrUtil.isNotBlank(appListStr)) {
                try {
                    List<String> appIds = Arrays.asList(appListStr.replace("[", "").replace("]", "").replace("\"", "").split(","));
                    List<App> apps = appRepository.findByIds(appIds);
                    item.put("appDetailList", apps.stream()
                            .map(this::convertAppToMap)
                            .collect(Collectors.toList()));
                } catch (Exception e) {
                    log.error("解析应用列表失败", e);
                }
            }

            list.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("data", list);
        return result;
    }

    /**
     * 删除快捷应用
     */
    @Transactional
    public void deleteApp(String id) {
        // 软删除通过update实现
    }

    /**
     * 根据用户ID删除所有快捷应用
     */
    @Transactional
    public void deleteAllByUserId(String userId) {
        appQuicklyRepository.deleteAllByUserId(userId);
    }

    /**
     * PO转Map
     */
    private Map<String, Object> convertToMap(AppQuickly quickly) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", quickly.getId());
        map.put("title", quickly.getTitle());
        map.put("appList", quickly.getAppList());
        map.put("img", quickly.getImg());
        map.put("sortNo", quickly.getSortNo());
        map.put("status", quickly.getStatus());
        map.put("createBy", quickly.getCreateBy());
        map.put("createTime", quickly.getCreateTime());
        map.put("updateBy", quickly.getUpdateBy());
        map.put("updateTime", quickly.getUpdateTime());
        return map;
    }

    /**
     * App转Map
     */
    private Map<String, Object> convertAppToMap(App app) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", app.getId());
        map.put("appName", app.getAppName());
        map.put("appNoun", app.getAppNoun());
        map.put("webIcon", app.getWebIcon());
        map.put("appIcon", app.getAppIcon());
        map.put("linkType", app.getLinkType());
        map.put("linkUrl", app.getLinkUrl());
        return map;
    }
}
