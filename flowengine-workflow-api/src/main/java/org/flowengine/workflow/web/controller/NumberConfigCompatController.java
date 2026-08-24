package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.application.workflow.service.NumberConfigApplicationService;
import org.flowengine.workflow.application.workflow.service.NumberConfigApplicationService.NumberConfigCommand;
import org.springframework.web.bind.annotation.*;

/**
 * 编号配置兼容控制器（最薄层级）。
 * <p>
 * 与前端 j 系统 {@code setNumber.vue} 的最简字段模型对齐：
 * <ul>
 *   <li>autoBeginNumber ↔ startValue</li>
 *   <li>autoNumberLength ↔ sequenceLength</li>
 * </ul>
 * <p>
 * 业务逻辑（事务、反查校验、SaveResult 构造）全部下沉到
 * {@link NumberConfigApplicationService}，本类只负责 HTTP 路由 + DTO ↔ Command 转换。
 *
 * @author flowengine
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/model/number/config")
@Tag(name = "编号配置(前端兼容)", description = "兼容前端 /workflow/model/number/config/* 调用")
public class NumberConfigCompatController {

    private final NumberConfigApplicationService numberConfigApplicationService;

    @GetMapping("/{definitionId}")
    @Operation(summary = "获取流程编号配置(兼容)")
    public R<NumberConfigVO> get(@PathVariable String definitionId) {
        NumberConfigCommand cmd = numberConfigApplicationService.getByDefinitionId(definitionId);
        NumberConfigVO vo = new NumberConfigVO();
        vo.setDefinitionId(cmd.getDefinitionId());
        vo.setAutoBeginNumber(cmd.getAutoBeginNumber());
        vo.setAutoNumberLength(cmd.getAutoNumberLength());
        return R.ok(vo);
    }

    @PostMapping
    @Operation(summary = "保存流程编号配置(兼容)")
    @SaCheckLogin
    public R<SaveResult> save(@RequestBody NumberConfigVO vo) {
        if (vo == null || vo.getDefinitionId() == null || vo.getDefinitionId().isBlank()) {
            return R.fail("definitionId不能为空");
        }
        NumberConfigCommand cmd = new NumberConfigCommand();
        cmd.setDefinitionId(vo.getDefinitionId());
        cmd.setAutoBeginNumber(vo.getAutoBeginNumber());
        cmd.setAutoNumberLength(vo.getAutoNumberLength());

        // Service 在事务内做 UPSERT + 同事务内反查校验；任一不通过即抛 IllegalStateException 触发回滚
        // → 由全局异常处理器映射为 R.fail(500, msg)。
        // Controller 正常返回即代表 result.saved===true。
        SaveResult result = numberConfigApplicationService.save(cmd);
        log.info("保存流程编号配置完成: definitionId={}, saved={}", vo.getDefinitionId(), result.isSaved());
        return R.ok(result);
    }

    /**
     * 与前端 {@code NumberConfigVO} 字段保持一致：autoBeginNumber / autoNumberLength。
     */
    @Data
    public static class NumberConfigVO {
        private String definitionId;
        private Long autoBeginNumber;
        private Integer autoNumberLength;
    }
}
