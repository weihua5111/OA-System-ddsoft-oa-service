package org.flowengine.admin.application.market.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.service.IMarketAppClassifyService;
import org.flowengine.admin.application.market.service.IMarketAppService;
import org.flowengine.admin.application.market.vo.MarketAppClassifyTreeVO;
import org.flowengine.admin.application.market.vo.MarketAppDetailVO;
import org.flowengine.admin.application.market.vo.MarketAppSimpleVO;
import org.flowengine.admin.domain.model.market.entity.MarketAppEntity;
import org.flowengine.admin.domain.model.market.entity.MarketAppInstallEntity;
import org.flowengine.admin.domain.model.market.repository.MarketAppInstallRepository;
import org.flowengine.admin.domain.model.market.repository.MarketAppRepository;
import org.flowengine.common.result.PageResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 应用市场-应用管理服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketAppServiceImpl implements IMarketAppService {

    private final MarketAppRepository appRepository;
    private final MarketAppInstallRepository installRepository;
    private final IMarketAppClassifyService classifyService;
    private final ObjectMapper objectMapper;

    @Value("${flowengine.market.default-page-size:10}")
    private Integer defaultPageSize;

    @Value("${flowengine.market.default-limit:20}")
    private Integer defaultLimit;

    @Override
    public PageResult<MarketAppDetailVO> page(MarketAppPageDTO dto) {
        Integer pageNo = dto.getPageNo() != null && dto.getPageNo() > 0 ? dto.getPageNo() : 1;
        Integer pageSize = dto.getPageSize() != null && dto.getPageSize() > 0 ? dto.getPageSize() : defaultPageSize;

        List<MarketAppEntity> list = appRepository.findPage(
                dto.getAppGroup(), dto.getBoutique(), dto.getRecommend(),
                dto.getAppName(), dto.getStatus(), pageNo, pageSize);
        Long total = appRepository.count(
                dto.getAppGroup(), dto.getBoutique(), dto.getRecommend(),
                dto.getAppName(), dto.getStatus());

        List<Long> installedAppIds = getInstalledAppIds();
        List<MarketAppDetailVO> voList = list.stream()
                .map(entity -> toDetailVO(entity, installedAppIds))
                .collect(Collectors.toList());

        return PageResult.of(voList, total, pageNo, pageSize);
    }

    @Override
    public MarketAppDetailVO getById(Long id) {
        var entity = appRepository.findById(id);
        if (entity.isEmpty()) {
            return null;
        }
        List<Long> installedAppIds = getInstalledAppIds();
        return toDetailVO(entity.get(), installedAppIds);
    }

    @Override
    @Transactional
    public Long create(MarketAppCreateDTO dto) {
        MarketAppEntity entity = new MarketAppEntity();
        entity.setAppName(dto.getAppName());
        entity.setAppGroup(dto.getAppGroup());
        entity.setAppGroupName(dto.getAppGroupName());
        entity.setAppNoun(dto.getAppNoun());
        entity.setWebIcon(dto.getWebIcon());
        entity.setPrice(dto.getPrice());
        entity.setTrialVersion(dto.getTrialVersion());
        entity.setTwoLevelApp(dto.getTwoLevelApp() != null ? dto.getTwoLevelApp() : MarketAppEntity.NO);
        entity.setRecommend(dto.getRecommend() != null ? dto.getRecommend() : MarketAppEntity.NO);
        entity.setBoutique(dto.getBoutique() != null ? dto.getBoutique() : MarketAppEntity.NO);
        entity.setSelected(dto.getSelected() != null ? dto.getSelected() : MarketAppEntity.NO);
        entity.setDescription(dto.getDescription());
        entity.setDetailDescription(dto.getDetailDescription());
        entity.setScreenshots(dto.getScreenshots());
        entity.setVersion(dto.getVersion());
        entity.setMinVersion(dto.getMinVersion());
        entity.setDeveloper(dto.getDeveloper());
        entity.setContact(dto.getContact());
        entity.setWebsite(dto.getWebsite());
        entity.setSort(dto.getSort() != null ? dto.getSort() : 0);
        entity.setStatus(dto.getStatus() != null ? dto.getStatus() : MarketAppEntity.STATUS_ENABLED);
        entity.setInstallCount(0);

        return appRepository.save(entity);
    }

    @Override
    @Transactional
    public boolean update(MarketAppUpdateDTO dto) {
        var entity = appRepository.findById(dto.getId());
        if (entity.isEmpty()) {
            return false;
        }

        entity.get().setAppName(dto.getAppName());
        entity.get().setAppGroup(dto.getAppGroup());
        entity.get().setAppGroupName(dto.getAppGroupName());
        entity.get().setAppNoun(dto.getAppNoun());
        entity.get().setWebIcon(dto.getWebIcon());
        entity.get().setPrice(dto.getPrice());
        entity.get().setTrialVersion(dto.getTrialVersion());
        entity.get().setTwoLevelApp(dto.getTwoLevelApp());
        entity.get().setRecommend(dto.getRecommend());
        entity.get().setBoutique(dto.getBoutique());
        entity.get().setSelected(dto.getSelected());
        entity.get().setDescription(dto.getDescription());
        entity.get().setDetailDescription(dto.getDetailDescription());
        entity.get().setScreenshots(dto.getScreenshots());
        entity.get().setVersion(dto.getVersion());
        entity.get().setMinVersion(dto.getMinVersion());
        entity.get().setDeveloper(dto.getDeveloper());
        entity.get().setContact(dto.getContact());
        entity.get().setWebsite(dto.getWebsite());
        if (dto.getSort() != null) {
            entity.get().setSort(dto.getSort());
        }
        if (dto.getStatus() != null) {
            entity.get().setStatus(dto.getStatus());
        }

        return appRepository.update(entity.get());
    }

    @Override
    @Transactional
    public boolean delete(Long id) {
        return appRepository.deleteById(id);
    }

    @Override
    public List<MarketAppSimpleVO> getBoutiqueApps(Integer limit) {
        Integer actualLimit = limit != null && limit > 0 ? limit : defaultLimit;
        List<MarketAppEntity> list = appRepository.findBoutiqueApps(actualLimit);
        List<Long> installedAppIds = getInstalledAppIds();
        return list.stream()
                .map(entity -> toSimpleVO(entity, installedAppIds))
                .collect(Collectors.toList());
    }

    @Override
    public List<MarketAppSimpleVO> getRecommendApps(Integer limit) {
        Integer actualLimit = limit != null && limit > 0 ? limit : defaultLimit;
        List<MarketAppEntity> list = appRepository.findRecommendApps(actualLimit);
        List<Long> installedAppIds = getInstalledAppIds();
        return list.stream()
                .map(entity -> toSimpleVO(entity, installedAppIds))
                .collect(Collectors.toList());
    }

    @Override
    public List<MarketAppSimpleVO> search(String keyword, Integer limit) {
        if (StrUtil.isBlank(keyword)) {
            return Collections.emptyList();
        }
        Integer actualLimit = limit != null && limit > 0 ? limit : defaultLimit;
        List<MarketAppEntity> list = appRepository.search(keyword, actualLimit);
        List<Long> installedAppIds = getInstalledAppIds();
        return list.stream()
                .map(entity -> toSimpleVO(entity, installedAppIds))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public boolean install(Long appId) {
        var app = appRepository.findById(appId);
        if (app.isEmpty()) {
            log.warn("应用不存在: appId={}", appId);
            return false;
        }

        Long tenantId = getCurrentTenantId();
        var existing = installRepository.findByAppIdAndTenantId(appId, tenantId);

        if (existing.isPresent() && MarketAppInstallEntity.STATUS_INSTALLED.equals(existing.get().getStatus())) {
            log.info("应用已安装: appId={}, tenantId={}", appId, tenantId);
            return true;
        }

        MarketAppInstallEntity installRecord = new MarketAppInstallEntity();
        installRecord.setAppId(appId);
        installRecord.setTenantId(tenantId);
        installRecord.setVersion(app.get().getVersion());
        installRecord.setStatus(MarketAppInstallEntity.STATUS_INSTALLED);
        installRecord.setInstallTime(LocalDateTime.now());
        installRecord.setCompleteTime(LocalDateTime.now());

        if (existing.isPresent()) {
            installRecord.setId(existing.get().getId());
            installRepository.update(installRecord);
        } else {
            installRepository.save(installRecord);
        }

        appRepository.incrementInstallCount(appId);
        log.info("应用安装成功: appId={}, tenantId={}", appId, tenantId);
        return true;
    }

    @Override
    @Transactional
    public boolean uninstall(Long appId) {
        Long tenantId = getCurrentTenantId();
        var existing = installRepository.findByAppIdAndTenantId(appId, tenantId);

        if (existing.isEmpty() || MarketAppInstallEntity.STATUS_UNINSTALLED.equals(existing.get().getStatus())) {
            log.info("应用未安装，无需卸载: appId={}, tenantId={}", appId, tenantId);
            return true;
        }

        existing.get().setStatus(MarketAppInstallEntity.STATUS_UNINSTALLED);
        existing.get().setUninstallTime(LocalDateTime.now());
        installRepository.update(existing.get());

        log.info("应用卸载成功: appId={}, tenantId={}", appId, tenantId);
        return true;
    }

    @Override
    public List<MarketAppSimpleVO> getInstalledApps() {
        Long tenantId = getCurrentTenantId();
        List<MarketAppInstallEntity> installList = installRepository.findByTenantId(tenantId);

        if (CollUtil.isEmpty(installList)) {
            return Collections.emptyList();
        }

        List<Long> appIds = installList.stream()
                .filter(i -> MarketAppInstallEntity.STATUS_INSTALLED.equals(i.getStatus()))
                .map(MarketAppInstallEntity::getAppId)
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(appIds)) {
            return Collections.emptyList();
        }

        return appIds.stream()
                .map(appRepository::findById)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .map(app -> toSimpleVO(app, appIds))
                .collect(Collectors.toList());
    }

    private MarketAppDetailVO toDetailVO(MarketAppEntity entity, List<Long> installedAppIds) {
        MarketAppDetailVO vo = new MarketAppDetailVO();
        vo.setId(entity.getId());
        vo.setAppName(entity.getAppName());
        vo.setAppGroup(entity.getAppGroup());
        vo.setAppGroupName(entity.getAppGroupName());
        vo.setAppNoun(entity.getAppNoun());
        vo.setWebIcon(entity.getWebIcon());
        vo.setPrice(entity.getPrice());
        vo.setTrialVersion(entity.getTrialVersion());
        vo.setTwoLevelApp(entity.getTwoLevelApp());
        vo.setRecommend(entity.getRecommend());
        vo.setBoutique(entity.getBoutique());
        vo.setSelected(entity.getSelected());
        vo.setDescription(entity.getDescription());
        vo.setDetailDescription(entity.getDetailDescription());
        vo.setVersion(entity.getVersion());
        vo.setMinVersion(entity.getMinVersion());
        vo.setDeveloper(entity.getDeveloper());
        vo.setContact(entity.getContact());
        vo.setWebsite(entity.getWebsite());
        vo.setInstallCount(entity.getInstallCount());
        vo.setSort(entity.getSort());
        vo.setStatus(entity.getStatus());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());

        if (installedAppIds != null && installedAppIds.contains(entity.getId())) {
            vo.setInstalled(MarketAppEntity.YES);
        } else {
            vo.setInstalled(MarketAppEntity.NO);
        }

        if (StrUtil.isNotBlank(entity.getScreenshots())) {
            try {
                List<String> screenshots = objectMapper.readValue(
                        entity.getScreenshots(), new TypeReference<List<String>>() {});
                vo.setScreenshotList(screenshots);
            } catch (Exception e) {
                log.warn("解析截图失败: {}", entity.getScreenshots());
                vo.setScreenshotList(new ArrayList<>());
            }
        }

        return vo;
    }

    private MarketAppSimpleVO toSimpleVO(MarketAppEntity entity, List<Long> installedAppIds) {
        MarketAppSimpleVO vo = new MarketAppSimpleVO();
        vo.setId(entity.getId());
        vo.setAppName(entity.getAppName());
        vo.setAppGroup(entity.getAppGroup());
        vo.setAppGroupName(entity.getAppGroupName());
        vo.setWebIcon(entity.getWebIcon());
        vo.setPrice(entity.getPrice());
        vo.setCreateTime(entity.getCreateTime());

        if (installedAppIds != null && installedAppIds.contains(entity.getId())) {
            vo.setInstalled(MarketAppEntity.YES);
        } else {
            vo.setInstalled(MarketAppEntity.NO);
        }

        return vo;
    }

    private List<Long> getInstalledAppIds() {
        Long tenantId = getCurrentTenantId();
        return installRepository.findInstalledAppIds(tenantId);
    }

    private Long getCurrentTenantId() {
        return 1L;
    }
}
