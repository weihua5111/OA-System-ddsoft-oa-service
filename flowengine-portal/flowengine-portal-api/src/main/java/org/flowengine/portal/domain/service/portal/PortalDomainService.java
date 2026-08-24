package org.flowengine.portal.domain.service.portal;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.portal.domain.model.portal.aggregate.PortalPage;
import org.flowengine.portal.domain.model.portal.aggregate.PortalWidget;
import org.flowengine.portal.domain.model.portal.value.WidgetType;
import org.flowengine.portal.domain.repository.portal.PortalPageRepository;

import java.util.List;
import java.util.Optional;

/**
 * 门户领域服务
 * 负责门户页面的业务逻辑处理
 *
 * @author 陈伟华 Team
 */
@Slf4j
public class PortalDomainService {

    private final PortalPageRepository pageRepository;

    public PortalDomainService(PortalPageRepository pageRepository) {
        this.pageRepository = pageRepository;
    }

    /**
     * 创建门户页面
     */
    public PortalPage createPage(String pageName, String pageCode, String pageTitle,
                                  String description, Integer pageType, Long createBy,
                                  String createByName, String tenantId) {
        // 校验页面编码唯一性
        if (pageRepository.existsByPageCode(pageCode)) {
            throw new IllegalStateException("页面编码已存在: " + pageCode);
        }

        PortalPage page = PortalPage.create(pageName, pageCode, pageTitle, pageType, createBy, tenantId);
        page.setDescription(description);
        page.setCreateByName(createByName);

        PortalPage saved = pageRepository.save(page);
        log.info("门户页面创建成功: pageId={}, pageCode={}", saved.getPageId(), pageCode);

        return saved;
    }

    /**
     * 更新门户页面
     */
    public PortalPage updatePage(String pageId, String pageName, String pageTitle,
                                 String description, String layoutConfig, String themeConfig,
                                 Long updateBy) {
        Optional<PortalPage> pageOpt = pageRepository.findById(pageId);
        if (pageOpt.isEmpty()) {
            throw new IllegalArgumentException("页面不存在: " + pageId);
        }

        PortalPage page = pageOpt.get();

        if (pageName != null && !pageName.trim().isEmpty()) {
            page.setPageName(pageName);
        }
        if (pageTitle != null) {
            page.setPageTitle(pageTitle);
        }
        if (description != null) {
            page.setDescription(description);
        }
        if (layoutConfig != null || themeConfig != null) {
            page.updateLayout(layoutConfig, themeConfig);
        }
        page.setUpdateBy(updateBy);
        page.setUpdateTime(java.time.LocalDateTime.now());

        PortalPage updated = pageRepository.update(page);
        log.info("门户页面更新成功: pageId={}", pageId);

        return updated;
    }

    /**
     * 发布页面
     */
    public PortalPage publishPage(String pageId, Long operatorId) {
        Optional<PortalPage> pageOpt = pageRepository.findById(pageId);
        if (pageOpt.isEmpty()) {
            throw new IllegalArgumentException("页面不存在: " + pageId);
        }

        PortalPage page = pageOpt.get();

        // 加载组件
        List<PortalWidget> widgets = pageRepository.findWidgetsByPageId(pageId);
        page.setWidgets(widgets);

        page.publish();

        PortalPage published = pageRepository.update(page);
        log.info("门户页面发布成功: pageId={}", pageId);

        return published;
    }

    /**
     * 下线页面
     */
    public void offlinePage(String pageId, Long operatorId) {
        Optional<PortalPage> pageOpt = pageRepository.findById(pageId);
        if (pageOpt.isEmpty()) {
            throw new IllegalArgumentException("页面不存在: " + pageId);
        }

        PortalPage page = pageOpt.get();
        page.offline();
        page.setUpdateBy(operatorId);

        pageRepository.update(page);
        log.info("门户页面下线成功: pageId={}", pageId);
    }

    /**
     * 删除页面
     */
    public void deletePage(String pageId, Long operatorId) {
        Optional<PortalPage> pageOpt = pageRepository.findById(pageId);
        if (pageOpt.isEmpty()) {
            throw new IllegalArgumentException("页面不存在: " + pageId);
        }

        PortalPage page = pageOpt.get();
        if (page.isPublished()) {
            throw new IllegalStateException("已发布的页面不允许删除，请先下线");
        }

        page.markDeleted();
        pageRepository.deleteById(pageId);
        log.info("门户页面删除成功: pageId={}", pageId);
    }

    /**
     * 设为默认页面
     */
    public void setDefaultPage(String pageId, Long operatorId) {
        Optional<PortalPage> pageOpt = pageRepository.findById(pageId);
        if (pageOpt.isEmpty()) {
            throw new IllegalArgumentException("页面不存在: " + pageId);
        }

        PortalPage page = pageOpt.get();
        page.setAsDefault();
        page.setUpdateBy(operatorId);

        pageRepository.update(page);
        log.info("设置默认页面成功: pageId={}", pageId);
    }

    /**
     * 添加组件
     */
    public PortalWidget addWidget(String pageId, String widgetCode, String widgetName,
                                   String widgetType, String configJson, String dataSource,
                                   Long createBy) {
        Optional<PortalPage> pageOpt = pageRepository.findById(pageId);
        if (pageOpt.isEmpty()) {
            throw new IllegalArgumentException("页面不存在: " + pageId);
        }

        // 校验组件编码唯一性
        if (pageRepository.existsWidgetCodeInPage(pageId, widgetCode)) {
            throw new IllegalStateException("组件编码已存在: " + widgetCode);
        }

        WidgetType type = WidgetType.fromCode(widgetType);

        PortalWidget widget = PortalWidget.create(pageId, widgetCode, widgetName,
            widgetType, dataSource, createBy);
        widget.setConfigJson(configJson);

        PortalWidget saved = pageRepository.saveWidget(widget);
        log.info("组件添加成功: pageId={}, widgetId={}", pageId, saved.getWidgetId());

        return saved;
    }

    /**
     * 更新组件
     */
    public PortalWidget updateWidget(String widgetId, String configJson, String dataSource,
                                      String layoutPosition, Integer span, Long updateBy) {
        Optional<PortalWidget> widgetOpt = pageRepository.findWidgetById(widgetId);
        if (widgetOpt.isEmpty()) {
            throw new IllegalArgumentException("组件不存在: " + widgetId);
        }

        PortalWidget widget = widgetOpt.get();

        if (configJson != null) {
            widget.updateConfig(configJson);
        }
        if (dataSource != null) {
            widget.updateDataSource(dataSource);
        }
        if (layoutPosition != null) {
            widget.setLayout(layoutPosition, span);
        }
        widget.setUpdateBy(updateBy);

        PortalWidget updated = pageRepository.updateWidget(widget);
        log.info("组件更新成功: widgetId={}", widgetId);

        return updated;
    }

    /**
     * 删除组件
     */
    public void deleteWidget(String widgetId, Long operatorId) {
        Optional<PortalWidget> widgetOpt = pageRepository.findWidgetById(widgetId);
        if (widgetOpt.isEmpty()) {
            throw new IllegalArgumentException("组件不存在: " + widgetId);
        }

        PortalWidget widget = widgetOpt.get();
        widget.markDeleted();

        pageRepository.deleteWidgetById(widgetId);
        log.info("组件删除成功: widgetId={}", widgetId);
    }

    /**
     * 获取页面详情
     */
    public PortalPage getPageDetail(String pageId) {
        Optional<PortalPage> pageOpt = pageRepository.findById(pageId);
        if (pageOpt.isEmpty()) {
            throw new IllegalArgumentException("页面不存在: " + pageId);
        }

        PortalPage page = pageOpt.get();
        List<PortalWidget> widgets = pageRepository.findWidgetsByPageId(pageId);
        page.setWidgets(widgets);

        return page;
    }

    /**
     * 获取默认页面
     */
    public PortalPage getDefaultPage() {
        Optional<PortalPage> pageOpt = pageRepository.findDefaultPage();
        if (pageOpt.isEmpty()) {
            throw new IllegalArgumentException("未设置默认页面");
        }

        PortalPage page = pageOpt.get();
        List<PortalWidget> widgets = pageRepository.findWidgetsByPageId(page.getPageId());
        page.setWidgets(widgets);

        return page;
    }

    /**
     * 获取所有启用的页面
     */
    public List<PortalPage> getAllEnabledPages() {
        return pageRepository.findAllEnabled();
    }

    /**
     * 获取用户的页面
     */
    public List<PortalPage> getPagesByCreator(Long createBy) {
        return pageRepository.findByCreateBy(createBy);
    }

    /**
     * 批量更新组件排序
     */
    public void reorderWidgets(String pageId, List<String> widgetIds) {
        for (int i = 0; i < widgetIds.size(); i++) {
            Optional<PortalWidget> widgetOpt = pageRepository.findWidgetById(widgetIds.get(i));
            if (widgetOpt.isPresent()) {
                PortalWidget widget = widgetOpt.get();
                widget.reorder(i + 1);
                pageRepository.updateWidget(widget);
            }
        }
        log.info("组件排序更新成功: pageId={}, count={}", pageId, widgetIds.size());
    }
}
