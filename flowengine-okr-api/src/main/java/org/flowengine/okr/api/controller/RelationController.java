package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.application.service.RelationApplicationService;
import org.flowengine.okr.domain.entity.FeOkrRelation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * OKR 通用关联接口：目标/关键结果 ↔ 任务、项目、日程、流程实例、合同、客户、其它目标/KR。
 *
 * <p>20261110-chenweihua：Bean 名显式带 okr 前缀 —— flowengine-api 里存在同名 Controller
 * 时 Spring 默认 bean 名（relationController）会与其它业务域撞名导致启动失败。
 *
 * <p>口径沿用阻塞项接口：读走 GET、写一律 POST（即便语义是"改/删"），
 * 避免同一份数据在浏览器历史里留下可重放的 GET 写操作。
 */
@Slf4j
@RestController("okrRelationController")
@RequestMapping("/okr/relation")
@RequiredArgsConstructor
public class RelationController {

    private final RelationApplicationService relationService;

    /** 某对象（objective / key_result）已挂的关联列表 */
    @SaCheckPermission("okr:relation:list")
    @GetMapping("/list/{sourceType}/{sourceId}")
    public R<List<FeOkrRelation>> list(@PathVariable String sourceType, @PathVariable Long sourceId) {
        return R.ok(relationService.listBySource(sourceType, sourceId));
    }

    /** 新增一条关联 */
    @SaCheckPermission("okr:relation:add")
    @PostMapping
    public R<Long> add(@RequestBody FeOkrRelation relation) {
        return R.ok(relationService.add(relation));
    }

    /** 批量新增（前端一次勾选多条业务对象） */
    @SaCheckPermission("okr:relation:add")
    @PostMapping("/batch")
    public R<List<Long>> addBatch(@RequestBody List<FeOkrRelation> relations) {
        return R.ok(relationService.addBatch(relations));
    }

    /** 删除一条关联 */
    @SaCheckPermission("okr:relation:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        relationService.remove(id);
        return R.ok();
    }
}
