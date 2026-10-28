package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.CrmExportCmd;
import org.flowengine.crm.application.cmd.ExportRecordCmd;
import org.flowengine.crm.application.export.CrmExportFile;
import org.flowengine.crm.application.service.CrmExportApplicationService;
import org.flowengine.crm.application.service.ExportRecordApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmExportRecord;
import org.flowengine.crm.domain.query.ExportRecordQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * 导出记录接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 *
 * <p><b>全量导出是异步任务</b>：{@code POST /crm/export-record/export} 建一条 processing 记录
 * 就返回 id，文件在后台线程池里生成；前端轮询 {@code GET /crm/export-record/{id}} 看进度，
 * 到 100 之后用 {@code GET /crm/export-record/{id}/download} 取文件。
 */
@Slf4j
@RestController("crmExportRecordController")
@RequestMapping("/crm/export-record")
@RequiredArgsConstructor
public class ExportRecordController {

    private final ExportRecordApplicationService exportRecordService;

    private final CrmExportApplicationService crmExportService;

    /** 导出记录分页列表 */
    @SaCheckPermission("crm:export-record:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmExportRecord>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    ExportRecordQuery query) {
        PageResult<FeCrmExportRecord> result = exportRecordService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 导出记录列表（下拉选择用） */
    @SaCheckPermission("crm:export-record:list")
    @GetMapping("/list")
    public R<List<FeCrmExportRecord>> list(ExportRecordQuery query) {
        return R.ok(exportRecordService.list(query));
    }

    /** 导出记录详情（即导出任务进度：status / progress / totalCount / errorMsg） */
    @SaCheckPermission("crm:export-record:query")
    @GetMapping("/{id}")
    public R<FeCrmExportRecord> detail(@PathVariable Long id) {
        return R.ok(exportRecordService.detail(id));
    }

    /** 新建导出记录 */
    @SaCheckPermission("crm:export-record:add")
    @PostMapping
    public R<String> create(@RequestBody ExportRecordCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(exportRecordService.create(cmd)));
    }

    /** 修改导出记录 */
    @SaCheckPermission("crm:export-record:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ExportRecordCmd cmd) {
        exportRecordService.update(cmd);
        return R.ok();
    }

    /** 删除导出记录 */
    @SaCheckPermission("crm:export-record:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        exportRecordService.remove(id);
        return R.ok();
    }

    /**
     * 创建全量导出任务。
     *
     * <p>20261026-chenweihua：立刻返回导出记录 id，不等文件生成完成 ——
     * 全量导出可能上万行，同步做会让请求挂几十秒，用户只看到转圈，
     * 还不知道任务到底成没成。
     */
    @SaCheckPermission("crm:export-record:add")
    @PostMapping("/export")
    public R<String> export(@RequestBody CrmExportCmd cmd) {
        return R.ok("操作成功", String.valueOf(crmExportService.createTask(cmd)));
    }

    /**
     * 下载导出文件（CSV）。
     *
     * <p>文件是后台生成的，处理中或失败的记录没有可下载的文件，由应用层拦截。
     */
    @SaCheckPermission("crm:export-record:query")
    @GetMapping("/{id}/download")
    public void download(@PathVariable Long id, HttpServletResponse response) throws IOException {
        CrmExportFile file = crmExportService.prepareDownload(id);
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", contentDisposition(file.getFileName()));
        Files.copy(file.getPath(), response.getOutputStream());
    }

    /**
     * 拼 Content-Disposition。
     *
     * <p>20261026-chenweihua：文件名是中文，ASCII 的 filename 段给老客户端兜底，
     * filename* 按 RFC 5987 编码给现代浏览器 —— 只写 ASCII 段的话中文名会变成乱码。
     */
    private String contentDisposition(String fileName) {
        String name = fileName == null ? "export.csv" : fileName;
        String ascii = name.replaceAll("[^\\x20-\\x7E]", "_").replace("\"", "'");
        String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
        return "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded;
    }
}
