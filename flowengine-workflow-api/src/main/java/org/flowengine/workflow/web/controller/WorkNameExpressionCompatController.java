package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.application.workflow.service.WorkNameExpressionApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkNameExpressionApplicationService.WorkNameExpressionCommand;
import org.springframework.web.bind.annotation.*;

/**
 * 工作名称表达式配置兼容控制器（最薄层级）。
 * <p>
 * 与前端 j 系统 {@code workNameExpression.vue} 同形字段对齐：
 * <ul>
 *   <li>{@code definitionId} ↔ 表字段 {@code proc_id}；</li>
 *   <li>{@code autoBeginNumber} ↔ 表字段 {@code auto_begin_number}；</li>
 *   <li>{@code autoNumberLength} ↔ 表字段 {@code auto_number_length}；</li>
 *   <li>{@code workNameExpression} ↔ 表字段 {@code work_name_expression}；</li>
 *   <li>{@code maxNumber} ↔ 表字段 {@code max_number}。</li>
 * </ul>
 * <p>
 * 接口路径与前端 {@code fetchGetWorkNameExpression} / {@code fetchSaveWorkNameExpressionV2}
 * 严格匹配，避免改前端：
 * <ul>
 *   <li>{@code GET  /workflow/model/workname/expression/{definitionId}}</li>
 *   <li>{@code POST /workflow/model/workname/expression}</li>
 * </ul>
 * <p>
 * 业务逻辑（事务、UPSERT、同事务内反查校验）全部下沉到
 * {@link WorkNameExpressionApplicationService}，本类只负责 HTTP 路由 + VO ↔ Command 转换。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController("wfWorkNameExpressionCompatController")
@RequiredArgsConstructor
@RequestMapping("/workflow/model/workname/expression")
@Tag(name = "工作名称表达式(前端兼容)", description = "兼容前端 /workflow/model/workname/expression/* 调用")
public class WorkNameExpressionCompatController {

    private final WorkNameExpressionApplicationService workNameExpressionApplicationService;

    /**
     * 获取工作名称表达式配置（兼容）。
     * <p>
     * 入参 {@code definitionId} 来自前端 props.definitionId（实际为流程定义实体的主键 ID）。
     * Service 内部转换为 proc_id 查询。
     *
     * @param definitionId 流程定义ID
     * @return 与前端 WorkNameExpressionDTO 同形的 VO
     */
    @GetMapping("/{definitionId}")
    @Operation(summary = "获取工作名称表达式(兼容)")
    public R<WorkNameExpressionVO> get(
            @Parameter(description = "流程定义ID") @PathVariable String definitionId) {
        log.info("获取工作名称表达式(兼容): definitionId={}", definitionId);
        WorkNameExpressionCommand cmd = workNameExpressionApplicationService.getByDefinitionId(definitionId);
        return R.ok(toVO(cmd));
    }

    /**
     * 保存工作名称表达式（兼容）。
     * <p>
     * Service 在事务内做 UPSERT + 同事务内反查校验，任一不通过抛
     * {@link IllegalStateException} 触发回滚，并由全局异常处理器映射为 {@code R.fail}。
     * Controller 正常返回即代表 result.saved === true。
     *
     * @param vo 前端 VO 同形入参（必填 definitionId）
     * @return {@link SaveResult}
     */
    @PostMapping
    @Operation(summary = "保存工作名称表达式(兼容)")
    @SaCheckLogin
    public R<SaveResult> save(@RequestBody WorkNameExpressionVO vo) {
        log.info("保存工作名称表达式(兼容): definitionId={}", vo == null ? null : vo.getDefinitionId());

        if (vo == null || vo.getDefinitionId() == null || vo.getDefinitionId().isBlank()) {
            return R.fail("definitionId不能为空");
        }

        WorkNameExpressionCommand cmd = new WorkNameExpressionCommand();
        cmd.setDefinitionId(vo.getDefinitionId());
        cmd.setAutoBeginNumber(vo.getAutoBeginNumber());
        cmd.setAutoNumberLength(vo.getAutoNumberLength());
        cmd.setWorkNameExpression(vo.getWorkNameExpression());
        cmd.setMaxNumber(vo.getMaxNumber());

        SaveResult result = workNameExpressionApplicationService.save(cmd);
        log.info("保存工作名称表达式完成(兼容): definitionId={}, saved={}", vo.getDefinitionId(), result.isSaved());
        return R.ok(result);
    }

    /**
     * VO ↔ Command 转换。
     * <p>
     * 之所以分离：Command 是 Service 内部传输对象（含 setter），VO 同时承担请求体反序列化与响应体序列化，
     * 拆开以后 Command 可独立演进（例如改名、加字段）而不影响 HTTP API。
     *
     * @param cmd Service 命令对象
     * @return HTTP VO
     */
    private WorkNameExpressionVO toVO(WorkNameExpressionCommand cmd) {
        WorkNameExpressionVO vo = new WorkNameExpressionVO();
        vo.setDefinitionId(cmd.getDefinitionId());
        vo.setAutoBeginNumber(cmd.getAutoBeginNumber());
        vo.setAutoNumberLength(cmd.getAutoNumberLength());
        vo.setWorkNameExpression(cmd.getWorkNameExpression());
        vo.setMaxNumber(cmd.getMaxNumber());
        return vo;
    }

    /**
     * 与前端 {@code WorkNameExpressionDTO} 字段保持一致的 HTTP VO。
     * <ul>
     *   <li>{@code definitionId}：流程定义ID；</li>
     *   <li>{@code autoBeginNumber}：自动编号计数器起始值；</li>
     *   <li>{@code autoNumberLength}：自动编号显示长度；</li>
     *   <li>{@code workNameExpression}：工作名称表达式（如 {@code 成建委发[{Y}]{N}号}）；</li>
     *   <li>{@code maxNumber}：当前最大编号（{N} 占位符递增用）。</li>
     * </ul>
     */
    @Data
    public static class WorkNameExpressionVO {
        private String definitionId;
        private Integer autoBeginNumber;
        private Integer autoNumberLength;
        private String workNameExpression;
        private Integer maxNumber;
    }
}