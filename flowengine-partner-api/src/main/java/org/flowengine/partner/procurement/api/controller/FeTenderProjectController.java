package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.procurement.application.service.FeTenderProjectService;
import org.flowengine.partner.procurement.application.view.ProjectDetail;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.query.FeTenderProjectQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 招标项目接口（契约 06 卷 §6.5.1 读/详情聚合 + §6.5.3 主档 CRUD）。
 *
 * <p>20261117-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）；
 * 详情 GET /{id} 一次拉全项目 + 标段 + 公告 + 里程碑。权限段 partner:procurement:project:list/edit
 * （菜单迁移 60 补）。create 回新 id（R.ok("操作成功", id)）；id 路径按 String 接收经 PartnerIds 转 Long。</p>
 */
@Slf4j
@RestController("tenderProjectController")
@RequestMapping("/partner/procurement/project")
@RequiredArgsConstructor
public class FeTenderProjectController {

    private final FeTenderProjectService projectService;

    @SaCheckPermission("partner:procurement:project:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderProject> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               FeTenderProjectQuery query) {
        PageResult<FeTenderProject> result = projectService.pageProject(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:project:list")
    @GetMapping("/{id}")
    public R<ProjectDetail> detail(@PathVariable String id) {
        return R.ok(projectService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:procurement:project:edit")
    @PostMapping
    public R<String> create(@RequestBody(required = false) FeTenderProject entity) {
        return R.ok("操作成功", String.valueOf(projectService.createProject(entity)));
    }

    @SaCheckPermission("partner:procurement:project:edit")
    @PutMapping
    public R<Void> update(@RequestBody(required = false) FeTenderProject entity) {
        projectService.updateProject(entity);
        return R.ok();
    }

    @SaCheckPermission("partner:procurement:project:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        projectService.deleteProject(PartnerIds.parseList(ids));
        return R.ok();
    }
}