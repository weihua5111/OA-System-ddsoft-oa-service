package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeExcelService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Controller 兼容层
 * 兼容前端 /fe/excel/* 路径调用
 */
@Slf4j
@RestController
@RequestMapping("/fe/excel")
@SaCheckLogin
public class FeExcelCompatController {

    private final FeExcelService excelService;

    public FeExcelCompatController(FeExcelService excelService) {
        this.excelService = excelService;
    }

    /**
     * /fe/excel/dataSelector/list）
     */
    @GetMapping("/dataSelector/list")
    public R<?> getDataSelectorList() {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<FeExcelService.DataSelectorConfig> configs = excelService.getDataSelectorList(userId);
            return R.ok(configs);
        } catch (Exception e) {
            log.error("获取数据选择器列表失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }
}
