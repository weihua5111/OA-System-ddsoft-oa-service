package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.api.vo.PageResultVO;
import org.flowengine.okr.application.cmd.CycleCmd;
import org.flowengine.okr.application.service.CycleApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 周期接口（方案 §4 M1）。
 * 20261010-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）。
 */
@Slf4j
@RestController("okrCycleController")
@RequestMapping("/okr/cycle")
@RequiredArgsConstructor
public class CycleController {

    private final CycleApplicationService cycleService;

    /** 周期分页列表 */
    @SaCheckPermission("okr:cycle:list")
    @GetMapping("/page")
    public R<PageResultVO<FeOkrCycle>> page(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String keyword) {
        PageResult<FeOkrCycle> result = cycleService.page(pageNum, pageSize, status, keyword);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 全部周期（下拉选择用） */
    @SaCheckPermission("okr:cycle:list")
    @GetMapping("/list")
    public R<List<FeOkrCycle>> list() {
        return R.ok(cycleService.listAll());
    }

    /** 当前周期 */
    @SaCheckPermission("okr:cycle:query")
    @GetMapping("/current")
    public R<FeOkrCycle> current() {
        return R.ok(cycleService.currentCycle());
    }

    /** 周期详情 */
    @SaCheckPermission("okr:cycle:query")
    @GetMapping("/{id}")
    public R<FeOkrCycle> detail(@PathVariable Long id) {
        return R.ok(cycleService.detail(id));
    }

    /** 新建周期 */
    @SaCheckPermission("okr:cycle:add")
    @PostMapping
    public R<Long> create(@RequestBody CycleCmd cmd) {
        return R.ok(cycleService.create(toEntity(cmd)));
    }

    /** 修改周期 */
    @SaCheckPermission("okr:cycle:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody CycleCmd cmd) {
        cycleService.update(toEntity(cmd));
        return R.ok();
    }

    /** 状态流转（draft → active → scoring → archived 单向） */
    @SaCheckPermission("okr:cycle:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable Long id, @RequestParam String status) {
        cycleService.changeStatus(id, CycleStatusEnum.ofCode(status));
        return R.ok();
    }

    /** 设为当前周期 */
    @SaCheckPermission("okr:cycle:edit")
    @PostMapping("/{id}/current")
    public R<Void> setCurrent(@PathVariable Long id) {
        cycleService.setCurrent(id);
        return R.ok();
    }

    /** 删除周期 */
    @SaCheckPermission("okr:cycle:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        cycleService.remove(id);
        return R.ok();
    }

    /** 命令对象 → 领域实体（HTTP 契约适配，属于 Controller 职责） */
    private FeOkrCycle toEntity(CycleCmd cmd) {
        FeOkrCycle cycle = new FeOkrCycle();
        cycle.setId(cmd.getId());
        cycle.setCycleName(cmd.getCycleName());
        cycle.setCycleCode(cmd.getCycleCode());
        cycle.setCycleType(cmd.getCycleType());
        cycle.setStartDate(cmd.getStartDate());
        cycle.setEndDate(cmd.getEndDate());
        cycle.setDeptId(cmd.getDeptId());
        cycle.setRemark(cmd.getRemark());
        return cycle;
    }
}
