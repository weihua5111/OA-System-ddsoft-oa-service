package org.flowengine.dynamic.web.dynamic;

import com.alibaba.excel.EasyExcel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.dynamic.application.dynamic.service.DynamicDataService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 20260329-陈伟华-动态表单数据控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/dynamic/data")
public class DynamicDataController {

    private final DynamicDataService dynamicDataService;

    /**
     * 20260329-陈伟华-查询动态表数据
     */
    @GetMapping("/list/{tableSign}")
    public R<Map<String, Object>> queryData(
            @PathVariable String tableSign,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String orderBy,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            var result = dynamicDataService.queryData(tableSign, keyword, orderBy, sort, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询动态表数据失败 tableSign={}", tableSign, e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-新增动态表数据
     */
    @PostMapping("/add/{tableSign}")
    public R<Long> addData(@PathVariable String tableSign, @RequestBody Map<String, Object> data) {
        try {
            Long id = dynamicDataService.addData(tableSign, data);
            return R.ok(id);
        } catch (Exception e) {
            log.error("新增动态表数据失败 tableSign={}", tableSign, e);
            return R.fail("新增失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-更新动态表数据
     */
    @PutMapping("/update/{tableSign}/{dataId}")
    public R<Void> updateData(
            @PathVariable String tableSign,
            @PathVariable Long dataId,
            @RequestBody Map<String, Object> data) {
        try {
            boolean result = dynamicDataService.updateData(tableSign, dataId, data);
            return result ? R.ok() : R.fail("更新失败");
        } catch (Exception e) {
            log.error("更新动态表数据失败 tableSign={}, dataId={}", tableSign, dataId, e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-删除动态表数据
     */
    @DeleteMapping("/delete/{tableSign}/{dataId}")
    public R<Void> deleteData(@PathVariable String tableSign, @PathVariable Long dataId) {
        try {
            boolean result = dynamicDataService.deleteData(tableSign, dataId);
            return result ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除动态表数据失败 tableSign={}, dataId={}", tableSign, dataId, e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-批量删除动态表数据
     */
    @DeleteMapping("/batchDelete/{tableSign}")
    public R<Void> batchDeleteData(@PathVariable String tableSign, @RequestBody List<Long> ids) {
        try {
            int count = dynamicDataService.batchDeleteData(tableSign, ids);
            return R.ok();
        } catch (Exception e) {
            log.error("批量删除动态表数据失败 tableSign={}", tableSign, e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-导入Excel数据
     */
    @PostMapping("/import/{tableSign}")
    public R<Map<String, Object>> importData(
            @PathVariable String tableSign,
            @RequestParam("file") MultipartFile file) {
        try {
            Map<String, Object> result = dynamicDataService.importData(tableSign, file);
            return R.ok(result);
        } catch (Exception e) {
            log.error("导入Excel数据失败 tableSign={}", tableSign, e);
            return R.fail("导入失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-导出Excel数据
     */
    @GetMapping("/export/{tableSign}")
    public R<Map<String, Object>> exportData(
            @PathVariable String tableSign,
            @RequestParam(required = false) String keyword) {
        try {
            String fileName = dynamicDataService.exportData(tableSign, keyword);
            Map<String, Object> result = Map.of("fileName", fileName);
            return R.ok(result);
        } catch (Exception e) {
            log.error("导出Excel数据失败 tableSign={}", tableSign, e);
            return R.fail("导出失败: " + e.getMessage());
        }
    }
}
