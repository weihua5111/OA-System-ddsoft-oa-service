package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeExcelService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260625-Excel Controller 兼容层
 * 兼容前端 /fe/excel/* 路径调用
 */
@Slf4j
@RestController
@RequestMapping("/fe/excel")
public class FeExcelCompatController {

    private final FeExcelService excelService;

    public FeExcelCompatController(FeExcelService excelService) {
        this.excelService = excelService;
    }

    /**
     * 20260625-获取数据选择器列表（兼容 /fe/excel/dataSelector/list）
     */
    @GetMapping("/dataSelector/list")
    public R<?> getDataSelectorList() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<FeExcelService.DataSelectorConfig> configs = excelService.getDataSelectorList(userId);
            return R.ok(configs);
        } catch (Exception e) {
            log.error("获取数据选择器列表失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }
}
