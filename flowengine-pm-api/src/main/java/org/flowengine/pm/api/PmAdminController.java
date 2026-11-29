package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.support.PmJobRunner;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * PM 定时任务运维接口（20261128-chenweihua）
 * <p>
 * 依赖：PmJobRunner（运行记录 + 重跑）。
 * 约束：仅在 pm:job:manage（超级管理员）下开放——重跑会触发全量快照/提醒，属高危动作。
 * 背景：定时任务失败此前只落日志，运维既看不到也重跑不了；本接口补「可观测 + 可重跑」。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/admin/job")
public class PmAdminController {

    private final PmJobRunner jobRunner;

    @SaCheckPermission("pm:job:manage")
    @GetMapping("/run")
    public R<List<Map<String, Object>>> runs(@RequestParam(required = false) Integer days) {
        return R.ok(jobRunner.recent(days == null ? 7 : days));
    }

    /**
     * 人工重跑：把指定任务当日的运行记录置为失败并释放锁，下一次调度即可重新执行。
     * 只重置状态，不直接触发执行——避免运维误点造成并发跑批。
     */
    @SaCheckPermission("pm:job:manage")
    @PostMapping("/{name}/rerun")
    public R<Integer> rerun(@PathVariable String name, @RequestParam(required = false) String date) {
        LocalDate day = date == null || date.isBlank() ? LocalDate.now() : LocalDate.parse(date);
        return R.ok(jobRunner.rerun(name, day));
    }
}
