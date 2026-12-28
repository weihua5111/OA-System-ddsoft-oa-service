package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.dto.AppAdminClassifySaveDTO;
import org.flowengine.admin.application.vo.AppAdminClassifyTreeVO;
import org.flowengine.admin.domain.model.business.entity.AppAdminClassifyEntity;

import java.util.List;

/**
 * /app-admin 独立应用分类服务。
 *
 * <p>只操作 sys_app_admin_classify，与 AppClassifyService（sys_app_classify）互不影响。
 */
public interface AppAdminClassifyService {

    /** 平铺列表，按排序号升序 */
    List<AppAdminClassifyEntity> list();

    /** 树形列表，一级分类的 parentId 允许是 0 或 NULL（存量数据两种写法都有） */
    List<AppAdminClassifyTreeVO> getTree();

    AppAdminClassifyEntity getById(Long id);

    List<AppAdminClassifyEntity> listByIds(List<Long> ids);

    /** 新增或更新；id 为空时新增，编码为空时自动生成；返回落库后的分类 ID */
    Long save(AppAdminClassifySaveDTO dto);

    /** 存在未删除的子分类时拒绝删除 */
    boolean delete(Long id);

    boolean deleteBatch(List<Long> ids);
}
