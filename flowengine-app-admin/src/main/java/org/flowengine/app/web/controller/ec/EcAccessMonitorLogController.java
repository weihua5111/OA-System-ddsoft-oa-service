package org.flowengine.app.web.controller.ec;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcAccessMonitorLogBo;
import org.flowengine.app.web.domain.vo.EcAccessMonitorLogVo;
import org.flowengine.app.web.service.IEcAccessMonitorLogService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 访问监控日志管理
 * <p>路径 /ec/access-monitor-log，无统一前缀。渲染进程与主进程分别以 source 区分上报。</p>
 */
@Slf4j
@Tag(name = "访问监控日志", description = "监控日志：分页、上报、批量上报、清空")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ec/access-monitor-log")
public class EcAccessMonitorLogController {

    /** 单页上限，防止误传超大 pageSize 退化为全表扫描 */
    private static final int MAX_PAGE_SIZE = 200;

    private final IEcAccessMonitorLogService monitorLogService;

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询监控日志", description = "支持 source/threatType/url/日期区间过滤")
    public R<PageResult<EcAccessMonitorLogVo>> page(EcAccessMonitorLogBo bo) {
        int pageNum = bo.getPageNum() != null ? bo.getPageNum()
                : (bo.getPageNo() != null ? bo.getPageNo() : 1);
        // 上限保护：即使误传超大 pageSize 也不会退化成全表载入
        int pageSize = Math.min(bo.getPageSize() != null ? bo.getPageSize() : 20, MAX_PAGE_SIZE);

        // 数据库层分页（监控日志无限增长，不可全表进内存）
        Page<EcAccessMonitorLogVo> p = monitorLogService.pageByCurrentUser(bo, pageNum, pageSize);
        PageResult<EcAccessMonitorLogVo> pr = new PageResult<>();
        pr.setList(p.getRecords());
        pr.setTotal(p.getTotal());
        pr.setPageNo(pageNum);
        pr.setPageSize(pageSize);
        return R.ok(pr);
    }

    @SaCheckLogin
    @PostMapping("/record")
    @Operation(summary = "上报单条监控日志")
    public R<Void> record(@Valid @RequestBody EcAccessMonitorLogBo bo) {
        return monitorLogService.record(bo) ? R.ok("success") : R.fail("上报失败");
    }

    @SaCheckLogin
    @PostMapping("/batch-record")
    @Operation(summary = "批量上报监控日志", description = "请求体为 {records:[...]}")
    public R<Void> batchRecord(@Valid @RequestBody BatchRecordRequest body) {
        return monitorLogService.batchRecord(body.getRecords()) ? R.ok("success") : R.fail("批量上报失败");
    }

    @SaCheckLogin
    @DeleteMapping("/clear")
    @Operation(summary = "清空监控日志")
    public R<Void> clear() {
        return monitorLogService.clear() ? R.ok("success") : R.fail("清空失败");
    }

    /** 批量上报外层包装，05 契约 §6.3 请求体形如 {"records":[...]} */
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BatchRecordRequest implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 嵌套元素同样走校验，缺 url 的记录在入库前就被拒绝 */
        @Valid
        private List<EcAccessMonitorLogBo> records;
    }
}
