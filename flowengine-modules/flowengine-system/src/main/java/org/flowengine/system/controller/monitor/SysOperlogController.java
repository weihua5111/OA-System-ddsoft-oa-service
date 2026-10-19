package org.flowengine.system.controller.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.excel.utils.ExcelUtil;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.bo.SysOperLogBo;
import org.flowengine.system.domain.vo.SysOperLogVo;
import org.flowengine.system.service.ISysOperLogService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 操作日志记录
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/monitor/operlog")
public class SysOperlogController extends BaseController {

    private final ISysOperLogService operLogService;

    /**
     * 获取操作日志记录列表
     */
    @SaCheckPermission("monitor:operlog:list")
    @GetMapping("/list")
    public TableDataInfo<SysOperLogVo> list(SysOperLogBo operLog, PageQuery pageQuery) {
        return operLogService.selectPageOperLogList(operLog, pageQuery);
    }

    /**
     * 导出操作日志记录列表
     */
    @Log(title = "操作日志", businessType = BusinessType.EXPORT)
    @SaCheckPermission("monitor:operlog:export")
    @PostMapping("/export")
    public void export(SysOperLogBo operLog, HttpServletResponse response) {
        List<SysOperLogVo> list = operLogService.selectOperLogList(operLog);
        ExcelUtil.exportExcel(list, "操作日志", SysOperLogVo.class, response);
    }

    /**
     * 批量删除操作日志记录
     * @param operIds 日志ids
     */
    @Log(title = "操作日志", businessType = BusinessType.DELETE)
    @SaCheckPermission("monitor:operlog:remove")
    @DeleteMapping("/{operIds}")
    public R<Void> remove(@PathVariable Long[] operIds) {
        return toAjax(operLogService.deleteOperLogByIds(operIds));
    }

    /**
     * 清理操作日志记录
     *
     * <p>20261019-安全加固（SEC-13-01）：此前只要持有 {@code monitor:operlog:remove} 权限码
     * 就能 {@code DELETE /monitor/operlog/clean} 清空整表。而本项目的应用账号同时具备业务数据
     * 删除权 —— 能删业务数据就能删审计痕迹，事后无法追责（任务书 13.7）。
     *
     * <p>现追加超管限制：非超管仍可按 id 批量删除（{@link #remove}，会留下删除记录本身之外的
     * 追溯可能），但不能整表清空。整表清理本身是低频运维动作，收紧到超管不影响正常使用。</p>
     */
    @Log(title = "操作日志", businessType = BusinessType.CLEAN)
    @SaCheckPermission("monitor:operlog:remove")
    @DeleteMapping("/clean")
    public R<Void> clean() {
        if (!LoginHelper.isSuperAdmin()) {
            log.warn("[操作日志] 非超管请求整表清理操作日志，已拒绝: userId={}", LoginHelper.getUserId());
            return R.fail("仅超级管理员可清理操作日志");
        }
        operLogService.cleanOperLog();
        return R.ok();
    }
}
