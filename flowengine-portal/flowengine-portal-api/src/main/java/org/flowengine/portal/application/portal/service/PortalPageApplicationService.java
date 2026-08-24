package org.flowengine.portal.application.portal.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.portal.domain.model.portal.aggregate.PortalPage;
import org.flowengine.portal.domain.model.portal.aggregate.PortalWidget;
import org.flowengine.portal.domain.service.portal.PortalDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 门户页面应用服务
 * <p>
 * 封装门户页面相关的业务用例，负责事务管理和用例编排。
 * Domain Service处理业务逻辑，Application Service处理事务边界。
 * </p>
 *
 * @author 陈伟华 Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortalPageApplicationService {

    private final PortalDomainService domainService;

    // ==================== 写操作（需要事务） ====================

    /**
     * 创建门户页面
     */
    @Transactional(rollbackFor = Exception.class)
    public PortalPage createPage(String pageName, String pageCode, String pageTitle,
                                  String description, Integer pageType, Long createBy,
                                  String createByName, String tenantId) {
        log.info("[PortalPageApplicationService] 创建门户页面, pageCode={}", pageCode);
        return domainService.createPage(pageName, pageCode, pageTitle, description,
            pageType, createBy, createByName, tenantId);
    }

    /**
     * 更新门户页面
     */
    @Transactional(rollbackFor = Exception.class)
    public PortalPage updatePage(String pageId, String pageName, String pageTitle,
                                 String description, String layoutConfig, String themeConfig,
                                 Long updateBy) {
        log.info("[PortalPageApplicationService] 更新门户页面, pageId={}", pageId);
        return domainService.updatePage(pageId, pageName, pageTitle, description,
            layoutConfig, themeConfig, updateBy);
    }

    /**
     * 发布页面
     */
    @Transactional(rollbackFor = Exception.class)
    public PortalPage publishPage(String pageId, Long operatorId) {
        log.info("[PortalPageApplicationService] 发布页面, pageId={}", pageId);
        return domainService.publishPage(pageId, operatorId);
    }

    /**
     * 下线页面
     */
    @Transactional(rollbackFor = Exception.class)
    public void offlinePage(String pageId, Long operatorId) {
        log.info("[PortalPageApplicationService] 下线页面, pageId={}", pageId);
        domainService.offlinePage(pageId, operatorId);
    }

    /**
     * 删除页面
     */
    @Transactional(rollbackFor = Exception.class)
    public void deletePage(String pageId, Long operatorId) {
        log.info("[PortalPageApplicationService] 删除页面, pageId={}", pageId);
        domainService.deletePage(pageId, operatorId);
    }

    /**
     * 设为默认页面
     */
    @Transactional(rollbackFor = Exception.class)
    public void setDefaultPage(String pageId, Long operatorId) {
        log.info("[PortalPageApplicationService] 设置默认页面, pageId={}", pageId);
        domainService.setDefaultPage(pageId, operatorId);
    }

    /**
     * 添加组件
     */
    @Transactional(rollbackFor = Exception.class)
    public PortalWidget addWidget(String pageId, String widgetCode, String widgetName,
                                   String widgetType, String configJson, String dataSource,
                                   Long createBy) {
        log.info("[PortalPageApplicationService] 添加组件, pageId={}, widgetCode={}", pageId, widgetCode);
        return domainService.addWidget(pageId, widgetCode, widgetName, widgetType,
            configJson, dataSource, createBy);
    }

    /**
     * 更新组件
     */
    @Transactional(rollbackFor = Exception.class)
    public PortalWidget updateWidget(String widgetId, String configJson, String dataSource,
                                      String layoutPosition, Integer span, Long updateBy) {
        log.info("[PortalPageApplicationService] 更新组件, widgetId={}", widgetId);
        return domainService.updateWidget(widgetId, configJson, dataSource,
            layoutPosition, span, updateBy);
    }

    /**
     * 删除组件
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteWidget(String widgetId, Long operatorId) {
        log.info("[PortalPageApplicationService] 删除组件, widgetId={}", widgetId);
        domainService.deleteWidget(widgetId, operatorId);
    }

    /**
     * 批量更新组件排序
     */
    @Transactional(rollbackFor = Exception.class)
    public void reorderWidgets(String pageId, List<String> widgetIds) {
        log.info("[PortalPageApplicationService] 更新组件排序, pageId={}, count={}", pageId, widgetIds.size());
        domainService.reorderWidgets(pageId, widgetIds);
    }

    // ==================== 查询方法（无需事务） ====================

    /**
     * 获取页面详情
     */
    public PortalPage getPageDetail(String pageId) {
        return domainService.getPageDetail(pageId);
    }

    /**
     * 获取默认页面
     */
    public PortalPage getDefaultPage() {
        return domainService.getDefaultPage();
    }

    /**
     * 获取所有启用的页面
     */
    public List<PortalPage> getAllEnabledPages() {
        return domainService.getAllEnabledPages();
    }

    /**
     * 获取用户的页面
     */
    public List<PortalPage> getPagesByCreator(Long createBy) {
        return domainService.getPagesByCreator(createBy);
    }
}
