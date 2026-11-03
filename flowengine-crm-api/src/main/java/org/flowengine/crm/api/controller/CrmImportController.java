package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmImportCommitVO;
import org.flowengine.crm.api.vo.CrmImportModuleVO;
import org.flowengine.crm.api.vo.CrmImportPreviewVO;
import org.flowengine.crm.api.vo.CrmImportTemplateVO;
import org.flowengine.crm.application.service.CrmImportApplicationService;
import org.flowengine.crm.domain.imports.CrmExcelReaderPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.List;

/**
 * 批量导入接口（BP-06）。
 *
 * <p>20261102-chenweihua：对应原型《批量导入》动态面板的四步 ——
 * 上传文件 → 数据预览 → 导入数据 → 导入记录。
 *
 * <p><b>文件在服务端解析，不在前端解析</b>：
 * 前端解析 Excel 要引入 xlsx 库（几百 KB），
 * 而且「前端解析的表头」与「后端认识的表头」一旦对不上，
 * 用户会看到一堆看不懂的报错。解析放在服务端，
 * 前端拿到的永远是「后端认识的那套字段」。
 *
 * <p><b>Controller 只做参数接收 → 转发 → 组装返回</b>（规范 R5）：
 * 解析走 {@link CrmExcelReaderPort} 端口（基础设施侧实现 fastexcel），
 * 编排走应用服务，Controller 不含业务规则。
 */
@Slf4j
@RestController("crmImportController")
@RequestMapping("/crm/import")
@RequiredArgsConstructor
public class CrmImportController {

    /** 允许上传的最大文件大小：10MB（与原型提示一致） */
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    private final CrmImportApplicationService importService;
    private final CrmExcelReaderPort excelReader;

    /**
     * 已接入批量导入的模块清单。
     *
     * <p>20261102-chenweihua：前端据此决定「导入」按钮给不给点 ——
     * 未接入的域按钮直接禁用并写清原因，不给点了只得到一句「尚未接入」的死入口。
     *
     * @return 模块标识列表
     */
    @SaCheckPermission("crm:import:template")
    @GetMapping("/modules")
    public R<List<CrmImportModuleVO>> modules() {
        return R.ok(importService.supportedModules());
    }

    /**
     * 取导入模板描述。
     *
     * @param module 模块标识（customer / contact / lead …）
     */
    @SaCheckPermission("crm:import:template")
    @GetMapping("/{module}/template")
    public R<CrmImportTemplateVO> template(@PathVariable String module) {
        return R.ok(importService.template(module));
    }

    /**
     * 上传文件并预览（第 2 步「数据预览」）。
     *
     * @param module 模块标识
     * @param file   上传的 xls / xlsx
     */
    @SaCheckPermission("crm:import:preview")
    @PostMapping("/{module}/preview")
    public R<CrmImportPreviewVO> preview(@PathVariable String module,
                                          @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return R.fail("请选择要导入的文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            return R.fail("文件大小不得大于 10MB");
        }
        String fileName = file.getOriginalFilename();
        try (InputStream inputStream = file.getInputStream()) {
            CrmExcelReaderPort.CrmExcelTable table = excelReader.read(inputStream);
            return R.ok(importService.preview(module, fileName, table.header(), table.rows()));
        } catch (java.io.IOException e) {
            log.warn("导入文件读取失败：{}", e.getMessage());
            return R.fail("文件读取失败，请重试");
        }
    }

    /**
     * 入库（第 3 步「导入数据」）。
     *
     * @param importId 第 2 步预览返回的导入记录 id
     */
    @SaCheckPermission("crm:import:commit")
    @PostMapping("/commit/{importId}")
    public R<CrmImportCommitVO> commit(@PathVariable Long importId) {
        return R.ok(importService.commit(importId));
    }
}
