package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.dto.AppPageDTO;
import org.flowengine.admin.application.vo.AppTreeVO;
import org.flowengine.admin.application.vo.AppVersionVO;
import org.flowengine.admin.domain.model.business.entity.AppEntity;

import java.util.List;

/**
 * 应用服务接口
 *
 * @author 陈伟华
 */
public interface AppService {

    /**
     * 根据分类ID获取应用列表
     */
    List<AppEntity> listByClassifyId(Long classifyId);

    /**
     * 根据ID获取应用
     */
    AppEntity getById(Long id);

    /**
     * 获取所有应用
     */
    List<AppEntity> list();

    /**
     * 获取显示的应用
     */
    List<AppEntity> listShow();

    /**
     * 保存应用（新增或更新）
     */
    boolean saveApp(Object entity);

    /**
     * 删除应用
     */
    boolean deleteApp(Long id);

    /**
     * 批量删除应用
     */
    boolean deleteBatch(List<Long> ids);

    /**
     * 启用应用
     */
    boolean enable(Long id);

    /**
     * 禁用应用
     */
    boolean disable(Long id);

    /**
     * 安装应用
     */
    boolean install(Long id);

    /**
     * 卸载应用
     */
    boolean uninstall(Long id);

    /**
     * 获取应用树形结构
     */
    List<AppTreeVO> getTree();

    /**
     * 分页查询
     */
    Object page(AppPageDTO dto);

    /**
     * 获取已启用的应用列表
     */
    List<AppEntity> listEnabled();

    /**
     * 获取已安装的应用列表
     */
    List<AppEntity> listInstalled();

    /**
     * 根据ID列表获取应用
     */
    List<AppEntity> listByIds(List<Long> ids);

    /**
     * 检查编码唯一性
     */
    boolean checkCodeUnique(AppEntity entity);

    /**
     * 检查名称唯一性
     */
    boolean checkNameUnique(AppEntity entity);

    /**
     * 获取应用版本列表
     */
    List<AppVersionVO> getVersions(Long appId);

    /**
     * 导出应用
     */
    AppEntity export(Long id);

    /**
     * 导入应用
     */
    AppEntity importApp(AppEntity app);
}
