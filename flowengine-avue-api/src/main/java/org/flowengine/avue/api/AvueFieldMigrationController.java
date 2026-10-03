package org.flowengine.avue.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.avue.application.migration.AvueFieldMigrationService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 20261003-chenweihua：G1 字段三步迁移 REST 接口（计划 8.5/G1，决策 H）
 * <p>
 * 契约（与 Service 职责一一对应）：
 * 1. plan 只做检测并生成 pending 计划，重测会作废旧 pending，不落库执行；
 * 2. execute / rollback 只重放记录里存档的 SQL，单事务原子，执行人记录在案；
 * 3. history 只出摘要（脚本正文不进列表，审计追溯按记录 ID 定位）。
 * <p>
 * 口径对齐：id 一律 String 进出防雪花精度丢失（同 AvueFreeFlowController）；
 * 权限分离——plan/history 属查询（avue:migration:query），execute/rollback
 * 属写操作（avue:migration:execute），与迁移脚本里的权限种子 9630/9631 一致。
 */
@RestController
@RequestMapping("/avue/migration")
@RequiredArgsConstructor
public class AvueFieldMigrationController {

    /** plan 请求体：formKey 必传，其余由服务端对最新发布设计态自行判定 */
    public record PlanReq(String formKey) {}

    private final AvueFieldMigrationService migrationService;

    /**
     * 漂移检测并生成迁移计划（pending），返回给前端确认后走 execute
     */
    @SaCheckPermission("avue:migration:query")
    @PostMapping("/plan")
    public R<List<Map<String, Object>>> plan(@RequestBody PlanReq req) {
        return R.ok(migrationService.plan(req.formKey(), LoginHelper.getUserIdStr()));
    }

    /**
     * 执行一条 pending 迁移（重放 forward SQL，单事务原子）
     */
    @SaCheckPermission("avue:migration:execute")
    @PostMapping("/{id}/execute")
    public R<Map<String, Object>> execute(@PathVariable String id) {
        return R.ok(migrationService.execute(parseId(id), LoginHelper.getUserIdStr()));
    }

    /**
     * 回滚一条已执行迁移（重放 rollback SQL；精度回滚可能截断已在迁移后写入的值）
     */
    @SaCheckPermission("avue:migration:execute")
    @PostMapping("/{id}/rollback")
    public R<Map<String, Object>> rollback(@PathVariable String id) {
        return R.ok(migrationService.rollback(parseId(id), LoginHelper.getUserIdStr()));
    }

    /**
     * 迁移历史（pending/done/rolled_back 全量，最新在前）
     */
    @SaCheckPermission("avue:migration:query")
    @GetMapping("/history")
    public R<List<Map<String, Object>>> history(@RequestParam String formKey) {
        return R.ok(migrationService.history(formKey));
    }

    /** String→Long：非法格式直接可读报错，不吞（口径同 AvueFreeFlowController） */
    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID 格式错误: " + raw);
        }
    }
}