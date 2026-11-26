package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmRecycleApplicationService;
import org.flowengine.pm.domain.model.entity.PmRecycle;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 回收站接口（20261127-chenweihua，契约 05 §27）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/recycle")
public class PmRecycleController {

    private final PmRecycleApplicationService recycleService;

    @SaCheckPermission("pm:recycle:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmRecycle>> page(@RequestParam(required = false) String projectId,
                                    @RequestParam(required = false) Integer pageNum,
                                    @RequestParam(required = false) Integer pageSize) {
        return R.ok(TableDataInfo.build(recycleService.page(PmIds.parse(projectId), pageNum, pageSize)));
    }

    @SaCheckPermission("pm:recycle:restore")
    @PostMapping("/{id}/restore")
    public R<Map<String, Object>> restore(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(recycleService.restore(longId));
    }

    @SaCheckPermission("pm:recycle:remove")
    @DeleteMapping("/{ids}")
    public R<Void> purge(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要清理的批次");
        }
        recycleService.purge(idList);
        return R.ok();
    }
}