package org.flowengine.portal.domain.repository.portal;

import org.flowengine.portal.domain.model.portal.aggregate.PortalPage;
import org.flowengine.portal.domain.model.portal.aggregate.PortalWidget;

import java.util.List;
import java.util.Optional;

/**
 * 门户页面仓储接口
 * 定义门户页面的持久化操作
 *
 * @author 陈伟华 Team
 */
public interface PortalPageRepository {

    /**
     * 根据ID查询页面
     */
    Optional<PortalPage> findById(String pageId);

    /**
     * 根据页面编码查询
     */
    Optional<PortalPage> findByPageCode(String pageCode);

    /**
     * 查询所有启用的页面
     */
    List<PortalPage> findAllEnabled();

    /**
     * 查询默认页面
     */
    Optional<PortalPage> findDefaultPage();

    /**
     * 根据创建人查询页面
     */
    List<PortalPage> findByCreateBy(Long createBy);

    /**
     * 保存页面
     */
    PortalPage save(PortalPage page);

    /**
     * 更新页面
     */
    PortalPage update(PortalPage page);

    /**
     * 删除页面（软删除）
     */
    void deleteById(String pageId);

    /**
     * 根据页面ID查询组件列表
     */
    List<PortalWidget> findWidgetsByPageId(String pageId);

    /**
     * 保存组件
     */
    PortalWidget saveWidget(PortalWidget widget);

    /**
     * 更新组件
     */
    PortalWidget updateWidget(PortalWidget widget);

    /**
     * 删除组件
     */
    void deleteWidgetById(String widgetId);

    /**
     * 根据ID查询组件
     */
    Optional<PortalWidget> findWidgetById(String widgetId);

    /**
     * 批量保存组件
     */
    List<PortalWidget> saveWidgets(List<PortalWidget> widgets);

    /**
     * 校验页面编码是否存在
     */
    boolean existsByPageCode(String pageCode);

    /**
     * 校验组件编码在页面中是否唯一
     */
    boolean existsWidgetCodeInPage(String pageId, String widgetCode);
}
