package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskQueryDTO;
import org.flowengine.oaproject.task.application.service.OaTaskExcelService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 任务 Excel 导入导出（P2-04）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/excel")
public class OaTaskExcelController extends OaTaskBaseController {

    private final OaTaskExcelService excelService;

    public OaTaskExcelController(OaTaskExcelService excelService) {
        this.excelService = excelService;
    }

    @GetMapping("/export")
    @SaCheckPermission("task:report:export")
    public void export(OaTaskQueryDTO query, HttpServletResponse response) throws Exception {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String name = URLEncoder.encode("任务导出", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + name + ".xlsx");
        excelService.export(query, getCurrentUserId(), response.getOutputStream());
    }

    @GetMapping("/template")
    public void template(HttpServletResponse response) throws Exception {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String name = URLEncoder.encode("任务导入模板", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + name + ".xlsx");
        excelService.template(response.getOutputStream());
    }

    @PostMapping("/import")
    @SaCheckPermission("task:task:add")
    public R<?> importExcel(@RequestPart("file") MultipartFile file) {
        return R.ok(excelService.importExcel(file, getCurrentUserId(), getCurrentUserName()));
    }
}