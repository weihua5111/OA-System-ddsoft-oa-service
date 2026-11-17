package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.view.ProjectDetail;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.query.FeTenderProjectQuery;

import java.util.List;

/**
 * 招标项目应用服务（契约 06 卷 §6.5.1 读 + §6.5.3 主档 CRUD 预留）。
 * 20261117-chenweihua：附录未列 version ⇒ 不做乐观锁；删除一律逻辑删。
 */
public interface FeTenderProjectService {

    PageResult<FeTenderProject> pageProject(int pageNum, int pageSize, FeTenderProjectQuery query);

    ProjectDetail detail(Long id);

    Long createProject(FeTenderProject entity);

    void updateProject(FeTenderProject entity);

    void deleteProject(List<Long> ids);
}