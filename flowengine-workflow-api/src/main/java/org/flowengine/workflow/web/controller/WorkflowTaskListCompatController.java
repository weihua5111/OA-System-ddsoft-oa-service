package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * {@code GET /workflow/task/list} 兼容端点。
 *
 * <p><b>背景（线上报错）</b>：日志出现
 * {@code WorkflowBusinessException: 任务不存在: list}。原因是老前端把任务列表打在
 * {@code /workflow/task/list}，而 {@link WorkflowTaskFrontendCompatController} 只有
 * {@code @GetMapping("/{taskId}")}（任务详情）能匹配上这个路径 —— Spring 把字面量
 * {@code "list"} 当成 taskId 传进 {@code getTaskDetail}，查不到就抛「任务不存在: list」，
 * 并被全局兜底 handler 打成整页堆栈。
 *
 * <p><b>修法</b>：补一个具名 {@code /list} 映射。按 {@code PathPattern} 的匹配规则，
 * 字面量段恒定优先于 {@code {taskId}} 模板段，因此 {@code /workflow/task/list} 会命中本类、
 * {@code /workflow/task/123456} 仍命中原详情接口，两条路径互不影响。
 *
 * <p><b>为什么不写进 compat 控制器</b>：该类的 {@code @RequestMapping} 同时挂了 5 个前缀，
 * 其中包括 {@code /workflow/workflow/freeflow}；而
 * {@link FreeFlowController} 已在同一前缀下注册了 {@code GET /list}（自由流程列表）。
 * 方法级映射会与类级前缀做笛卡尔积，若在 compat 里加 {@code /list}，
 * {@code /workflow/workflow/freeflow/list} 将被两个 handler 同时声明 ——
 * Spring 启动阶段即抛 {@code Ambiguous mapping}，整个应用起不来。
 * 所以本类单独只挂 {@code /workflow/task} 与 {@code /workflow/task/compat} 两个前缀。
 *
 * <p><b>不新增任何查询逻辑</b>：只做参数转发，按 {@code type} 分流到已有实现
 * （1=待办 {@code /todo}、2=已办 {@code /done}、其它或未传=全部 {@code /all}），
 * 三者的返回体形状本来就是同一套 {@code {list,total,pageNum,pageSize}}，
 * 前端无需区分。注入 compat 控制器而不是复制其筛选/分页代码，
 * 是为了保证两条入口的行为永远一致（口径只有一份）。
 *
 */
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/task", "/workflow/task/compat"})
@Tag(name = "流程任务列表(前端兼容)", description = "兼容老前端 /workflow/task/list 调用")
@SaCheckLogin
public class WorkflowTaskListCompatController {

    /** type=1：待办列表 */
    private static final String TYPE_TODO = "1";
    /** type=2：已办列表 */
    private static final String TYPE_DONE = "2";

    private final WorkflowTaskFrontendCompatController taskCompatController;

    /**
     * 任务列表（按 type 分流）。
     *
     * <p>参数命名与 {@code /todo}、{@code /all} 对齐；{@code done} 分支历史上不支持
     * keyword/sn/categoryId 过滤，故这些参数在 {@code type=2} 时不透传（与直接调
     * {@code /done} 的表现完全一致）。
     */
    @GetMapping("/list")
    @Operation(summary = "任务列表(兼容：type=1待办 / 2已办 / 其它为全部)")
    public R<Map<String, Object>> list(@RequestParam(required = false) String type,
                                       @RequestParam(required = false) String userId,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String sn,
                                       @RequestParam(required = false) String categoryId,
                                       @RequestParam(required = false) Integer page,
                                       @RequestParam(required = false) Integer pageNum,
                                       @RequestParam(required = false) Integer size,
                                       @RequestParam(required = false) Integer pageSize) {
        if (TYPE_TODO.equals(type)) {
            // name/procId 是 keyword/sn 的同义别名（compat 内部 firstNonBlank 取先非空者），
            // 这里不重复接收，直接传 null 保留原有语义。
            return taskCompatController.todo(userId, keyword, null, sn, null, categoryId,
                    page, pageNum, size, pageSize);
        }
        if (TYPE_DONE.equals(type)) {
            return taskCompatController.done(userId, page, pageNum, size, pageSize);
        }
        // 未传或传了未知值：按“个人视角五路并集”返回，与 /all 同口径。
        return taskCompatController.all(userId, keyword, sn, categoryId,
                page, pageNum, size, pageSize);
    }
}
