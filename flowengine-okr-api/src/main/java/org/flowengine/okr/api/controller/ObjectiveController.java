package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.api.vo.PageResultVO;
import org.flowengine.okr.application.cmd.ObjectiveCmd;
import org.flowengine.okr.application.service.ObjectiveApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 目标接口（方案 §4 M2）。
 * 20261010-chenweihua：Controller 不含业务规则。
 */
@Slf4j
@RestController("okrObjectiveController")
@RequestMapping("/okr/goal")
@RequiredArgsConstructor
public class ObjectiveController {

    private final ObjectiveApplicationService objectiveService;

    /** 目标分页列表 */
    @SaCheckPermission("okr:goal:list")
    @GetMapping("/page")
    public R<PageResultVO<FeOkrObjective>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                @RequestParam(required = false) Long cycleId,
                                                @RequestParam(required = false) Long ownerId,
                                                @RequestParam(required = false) Long deptId,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String keyword) {
        PageResult<FeOkrObjective> result = objectiveService.page(pageNum, pageSize, cycleId, ownerId, deptId, status, keyword);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 某周期全部目标（对齐树，前端自行装配） */
    @SaCheckPermission("okr:goal:list")
    @GetMapping("/tree")
    public R<List<FeOkrObjective>> tree(@RequestParam Long cycleId) {
        return R.ok(objectiveService.listByCycle(cycleId));
    }

    /** 目标详情 */
    @SaCheckPermission("okr:goal:query")
    @GetMapping("/{id}")
    public R<FeOkrObjective> detail(@PathVariable Long id) {
        return R.ok(objectiveService.detail(id));
    }

    /** 目标进度（按下属 KR 推算，纯展示不落库） */
    @SaCheckPermission("okr:goal:query")
    @GetMapping("/{id}/progress")
    public R<Integer> progress(@PathVariable Long id) {
        return R.ok(objectiveService.calcProgress(id));
    }

    /** 数量建议（软约束，返回文案或 null） */
    @SaCheckPermission("okr:goal:query")
    @GetMapping("/count-advice")
    public R<String> countAdvice(@RequestParam Long cycleId, @RequestParam Long ownerId) {
        return R.ok(objectiveService.countAdvice(cycleId, ownerId).orElse(null));
    }

    /** 新建目标 */
    @SaCheckPermission("okr:goal:add")
    @PostMapping
    public R<Long> create(@RequestBody ObjectiveCmd cmd) {
        return R.ok(objectiveService.create(toEntity(cmd)));
    }

    /** 修改目标 */
    @SaCheckPermission("okr:goal:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ObjectiveCmd cmd) {
        objectiveService.update(toEntity(cmd));
        return R.ok();
    }

    /**
     * 修改对齐（换父目标）。
     * 20261106-chenweihua：parentId 不传或传 0 = 解除对齐（变顶层）。
     * 独立端点而不是并入 /update：换父要连带重算子树层级、按新同级校验权重、防成环，
     * 与「改标题/改描述」不是一回事，见 {@code ObjectiveApplicationService#updateParent}。
     */
    @SaCheckPermission("okr:goal:edit")
    @PostMapping("/{id}/parent")
    public R<Void> updateParent(@PathVariable Long id, @RequestParam(required = false) Long parentId) {
        objectiveService.updateParent(id, parentId);
        return R.ok();
    }

    /** 放弃目标（原因必填） */
    @SaCheckPermission("okr:goal:edit")
    @PostMapping("/{id}/abandon")
    public R<Void> abandon(@PathVariable Long id, @RequestParam String reason) {
        objectiveService.abandon(id, reason);
        return R.ok();
    }

    /**
     * 修改可见性档位（需求 8）。
     * 20261110-chenweihua：详情页上「只改这一项」的入口，不重复提交整条目标，
     * 避免前端漏传某个字段被覆盖成空。权限沿用 okr:goal:edit（同一类动作，不新增权限码），
     * 「只有作者能改档位」这条更细的规则在服务层判，见 changeVisibility。
     */
    @SaCheckPermission("okr:goal:edit")
    @PostMapping("/{id}/visibility")
    public R<Void> changeVisibility(@PathVariable Long id, @RequestParam String visibility) {
        objectiveService.changeVisibility(id, visibility);
        return R.ok();
    }

    /** 删除目标 */
    @SaCheckPermission("okr:goal:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        objectiveService.remove(id);
        return R.ok();
    }

    private FeOkrObjective toEntity(ObjectiveCmd cmd) {
        FeOkrObjective objective = new FeOkrObjective();
        objective.setId(cmd.getId());
        objective.setCycleId(cmd.getCycleId());
        objective.setParentId(cmd.getParentId());
        objective.setTitle(cmd.getTitle());
        objective.setDescription(cmd.getDescription());
        objective.setOwnerId(cmd.getOwnerId());
        objective.setDeptId(cmd.getDeptId());
        objective.setWeight(cmd.getWeight());
        objective.setObjectiveType(cmd.getObjectiveType());
        objective.setProjectId(cmd.getProjectId());
        objective.setProjectNo(cmd.getProjectNo());
        objective.setIsPublic(cmd.getIsPublic());
        objective.setVisibility(cmd.getVisibility());
        objective.setAttachJson(cmd.getAttachJson());
        objective.setParticipantJson(cmd.getParticipantJson());
        objective.setCcJson(cmd.getCcJson());
        objective.setSortOrder(cmd.getSortOrder());
        // 20261110-chenweihua：补 collaboratorIds 的接线。Cmd 与服务层早就支持它，
        // 但这里一直是漏的，导致「协作人」在 HTTP 链路上被静默丢弃（只有单测能传进去）。
        // 需求 8 的「指定成员可见」就用这份名单，不接就等于该档位永远只有作者本人可见。
        objective.setCollaboratorIds(cmd.getCollaboratorIds());
        return objective;
    }
}
