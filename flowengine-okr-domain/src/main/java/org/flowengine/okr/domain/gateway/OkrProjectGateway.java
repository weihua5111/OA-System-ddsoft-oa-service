package org.flowengine.okr.domain.gateway;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 项目域网关（跨域只读通道）。
 * 20261010-chenweihua：方案 v3.1 §1.2 P3 决策 —— OKR 只读直连 fe_oa_project，不经 Controller。
 *
 * <p>为什么只读：OKR 只需读项目名称/编号/进度/状态做展示与联动，不写项目。
 * 只读直连把跨域风险压到最低，且待项目管理路径收敛后只需换本接口的实现。
 *
 * <p><b>明确不做</b>：不修复 /oa/project 与 /fe/oa-c/project 的路径断裂——那是项目域治理专项。
 */
public interface OkrProjectGateway {

    /**
     * 批量查项目简要信息（O 关联项目后展示）。
     *
     * @param projectIds 项目主键集合
     * @return projectId → 项目简要信息
     */
    Map<Long, OkrProjectBriefDTO> mapProjects(Collection<Long> projectIds);

    /**
     * 项目选择器（O 关联项目时用）。
     *
     * @param keyword 名称/编号模糊匹配，为空则返回最新若干条
     * @param limit   条数上限
     * @return 可选项目列表
     */
    List<OkrProjectBriefDTO> listSelectable(String keyword, int limit);
}
