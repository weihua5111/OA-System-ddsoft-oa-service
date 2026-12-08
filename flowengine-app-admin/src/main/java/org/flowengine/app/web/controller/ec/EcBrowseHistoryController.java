package org.flowengine.app.web.controller.ec;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcBrowseHistoryBo;
import org.flowengine.app.web.domain.vo.EcBrowseHistoryVo;
import org.flowengine.app.web.service.IEcBrowseHistoryService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 浏览历史管理
 * <p>路径 /ec/browse-history，无统一前缀。</p>
 */
@Slf4j
@Tag(name = "浏览历史管理", description = "浏览器历史：分页查询、记录访问、删除、清空、裁剪")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ec/browse-history")
public class EcBrowseHistoryController {

    /** 单页上限，防止误传超大 pageSize 退化为全表扫描 */
    private static final int MAX_PAGE_SIZE = 200;

    private final IEcBrowseHistoryService historyService;

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询浏览历史", description = "支持 keyword/startDate/endDate 过滤，visitTime 倒序")
    public R<PageResult<EcBrowseHistoryVo>> page(EcBrowseHistoryBo bo) {
        // 两套分页参数命名都接受
        int pageNum = bo.getPageNum() != null ? bo.getPageNum()
                : (bo.getPageNo() != null ? bo.getPageNo() : 1);
        int pageSize = Math.min(bo.getPageSize() != null ? bo.getPageSize() : 20, MAX_PAGE_SIZE);

        // 数据库层分页：历史随使用持续增长，不可全表进内存
        Page<EcBrowseHistoryVo> p = historyService.pageByCurrentUser(bo, pageNum, pageSize);
        PageResult<EcBrowseHistoryVo> pr = new PageResult<>();
        pr.setList(p.getRecords());
        pr.setTotal(p.getTotal());
        pr.setPageNo(pageNum);
        pr.setPageSize(pageSize);
        return R.ok(pr);
    }

    @SaCheckLogin
    @PostMapping("/record")
    @Operation(summary = "记录访问", description = "同 URL 更新访问时间而非新增")
    public R<Void> record(@Valid @RequestBody EcBrowseHistoryBo bo) {
        return historyService.record(bo) ? R.ok("success") : R.fail("记录失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除单条浏览历史")
    public R<Void> delete(@Parameter(description = "记录ID") @RequestParam Long id) {
        return historyService.delete(id) ? R.ok("success") : R.fail("删除失败，记录不存在");
    }

    @SaCheckLogin
    @DeleteMapping("/clear")
    @Operation(summary = "清空浏览历史")
    public R<Void> clear() {
        return historyService.clear() ? R.ok("success") : R.fail("清空失败");
    }

    @SaCheckLogin
    @DeleteMapping("/trim")
    @Operation(summary = "裁剪浏览历史", description = "按访问时间保留最近 keepCount 条")
    public R<Void> trim(@Parameter(description = "保留条数") @RequestParam(defaultValue = "200") Integer keepCount) {
        return keepCount != null && historyService.trim(keepCount) ? R.ok("success") : R.fail("裁剪失败");
    }
}
