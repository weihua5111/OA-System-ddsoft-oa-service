package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.domain.gateway.OkrProjectBriefDTO;
import org.flowengine.okr.domain.gateway.OkrProjectGateway;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 项目选择器接口（方案 §4 M8「项目选择器」，S4 交付项）。
 *
 * <p>20261010-chenweihua：网关端口与实现 S1 就已写好，但<b>一直没有 HTTP 出口</b>——
 * 前端「O 关联项目」时无从选择，功能等于没做。本控制器补上这一层。
 *
 * <p><b>本控制器只读</b>：不提供任何写项目的端点。OKR 对项目域的关系是
 * 「引用一个已存在的项目」，不是「管理项目」。任何在此处新增写操作的改动
 * 都违反方案 §5.2「跨域收敛为只读」。
 *
 * <p><b>权限</b>：选择器与回显都用 {@code okr:goal:list} 而非新开权限。
 * 理由是它们服务于「编辑目标」这一场景，能编辑目标的人本来就该能选项目；
 * 另开一个 {@code okr:project:list} 只会让权限表多一条几乎总是与前者同时授予的记录。
 */
@Slf4j
@RestController("okrProjectGatewayController")
@RequestMapping("/okr/project")
@RequiredArgsConstructor
public class ProjectGatewayController {

    private final OkrProjectGateway projectGateway;

    /**
     * 项目选择器：按名称/编号模糊搜索可选项目。
     *
     * @param keyword 关键词，为空则返回最新若干条
     * @param limit   条数上限（上限保护在网关内实现）
     */
    @SaCheckPermission("okr:goal:list")
    @GetMapping("/selectable")
    public R<List<OkrProjectBriefDTO>> selectable(@RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "50") int limit) {
        return R.ok(projectGateway.listSelectable(keyword, limit));
    }

    /**
     * 批量回显项目简要信息（目标列表/详情展示关联项目时用）。
     *
     * <p>20261010-chenweihua：用 GET + 重复参数而非 POST body ——
     * 这是纯读操作，用 POST 会误导调用方以为有副作用，也会被某些网关的
     * 幂等重试策略重复执行。
     *
     * @param projectIds 项目主键列表
     * @return projectId → 项目简要信息；查不到的项目不出现在结果里（不返回 null 占位，
     *         让调用方通过「key 是否存在」判断项目是否已被删除）
     */
    @SaCheckPermission("okr:goal:list")
    @GetMapping("/briefs")
    public R<Map<Long, OkrProjectBriefDTO>> briefs(@RequestParam(name = "projectIds") Collection<Long> projectIds) {
        return R.ok(projectGateway.mapProjects(projectIds));
    }
}
