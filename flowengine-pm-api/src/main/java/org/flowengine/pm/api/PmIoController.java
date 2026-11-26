package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.application.PmIoApplicationService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

/**
 * 导入导出接口（20261127-chenweihua，契约 05 §26）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/io")
public class PmIoController {

    private final PmIoApplicationService ioService;

    @SaCheckPermission("pm:io:import")
    @GetMapping("/template")
    public void template(@RequestParam String kind, HttpServletResponse response) {
        ioService.template(kind, response);
    }

    @SaCheckPermission("pm:io:import")
    @PostMapping(value = "/dry-run", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<Map<String, Object>> dryRun(@RequestPart("file") MultipartFile file,
                                         @RequestParam String kind,
                                         @RequestParam String projectId) throws IOException {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId 格式错误");
        }
        return R.ok(ioService.dryRun(kind, pid, file.getInputStream()));
    }

    @SaCheckPermission("pm:io:import")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<Map<String, Object>> importData(@RequestPart("file") MultipartFile file,
                                             @RequestParam String kind,
                                             @RequestParam String projectId) throws IOException {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId 格式错误");
        }
        return R.ok(ioService.importData(kind, pid, file.getInputStream()));
    }

    @SaCheckPermission("pm:io:export")
    @PostMapping("/export")
    public void export(@RequestParam String kind, @RequestParam String projectId,
                       @RequestParam Map<String, String> params, HttpServletResponse response) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            throw new ServiceException("projectId 格式错误");
        }
        ioService.export(kind, pid, params, response);
    }
}