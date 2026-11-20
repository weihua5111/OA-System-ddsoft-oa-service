package org.flowengine.dataquery.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.dataquery.api.dto.IdCmd;
import org.flowengine.dataquery.api.dto.StatusCmd;
import org.flowengine.dataquery.application.cmd.DataQuerySaveCmd;
import org.flowengine.dataquery.application.dto.DataQueryDetailVO;
import org.flowengine.dataquery.application.dto.DataQueryListVO;
import org.flowengine.dataquery.application.dto.PreviewVO;
import org.flowengine.dataquery.application.dto.QueryLogVO;
import org.flowengine.dataquery.application.service.DataQueryManageService;
import org.flowengine.dataquery.domain.common.PageResult;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.entity.DataQuerySource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 数据查询系统管理端接口。
 *
 * <p>20261116-chenweihua：Controller 只做「收参 → 转发 → 组装返回」。
 * 文件先整体读进内存（上限 1 万行，量级只有几 MB），避免把 InputStream 的生命周期
 * 交给应用层，也不会因为 try-with-resources 位置写错而提前关流。
 */
@Slf4j
@RestController("dataQueryManageController")
@RequestMapping("/data-query/manage")
@RequiredArgsConstructor
public class DataQueryManageController {

    private final DataQueryManageService manageService;

    @SaCheckPermission("dataquery:manage:list")
    @GetMapping("/list")
    public TableDataInfo<DataQueryListVO> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               @RequestParam(required = false) String keyword) {
        PageResult<DataQueryListVO> result = manageService.page(pageNum, pageSize, keyword);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("dataquery:manage:query")
    @GetMapping("/{id}")
    public R<DataQueryDetailVO> detail(@PathVariable String id) {
        return R.ok(manageService.detail(id));
    }

    /** 表格预解析：返回可选列、数据行数、前 3 行样例（不落库） */
    @SaCheckPermission("dataquery:manage:add")
    @PostMapping("/preview")
    public R<PreviewVO> preview(@RequestPart("file") MultipartFile file,
                                @RequestParam(required = false) Integer headerRow,
                                @RequestParam(required = false) Integer startRow) {
        return R.ok(manageService.preview(toBytes(file), fileName(file), headerRow, startRow));
    }

    /**
     * 按已留存的原表格预解析：编辑页改表头行/开始行时使用，不重新上传文件。
     */
    @SaCheckPermission("dataquery:manage:edit")
    @GetMapping("/{id}/preview")
    public R<PreviewVO> previewSource(@PathVariable String id,
                                      @RequestParam Integer headerRow,
                                      @RequestParam Integer startRow) {
        return R.ok(manageService.previewSource(id, headerRow, startRow));
    }

    /** 下载上传过的原始电子表格 */
    @SaCheckPermission("dataquery:manage:query")
    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadSource(@PathVariable String id) {
        DataQuerySource source = manageService.downloadSource(id);
        String downloadName = source.getFileName() == null || source.getFileName().isBlank()
                ? "data-query-source"
                : source.getFileName();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(downloadName, StandardCharsets.UTF_8)
                .build());
        headers.setContentLength(source.getContent().length);
        return new ResponseEntity<>(source.getContent(), headers, HttpStatus.OK);
    }

    @SaCheckPermission("dataquery:manage:add")
    @PostMapping("/save")
    public R<String> save(@RequestPart("file") MultipartFile file,
                          @RequestPart("config") DataQuerySaveCmd cmd) {
        return R.ok("操作成功", manageService.create(toBytes(file), fileName(file), cmd));
    }

    /** 编辑：file 可选，留空表示沿用原有表格数据 */
    @SaCheckPermission("dataquery:manage:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestPart(value = "file", required = false) MultipartFile file,
                          @RequestPart("config") DataQuerySaveCmd cmd) {
        byte[] content = file == null || file.isEmpty() ? null : toBytes(file);
        manageService.update(content, fileName(file), cmd);
        return R.ok();
    }

    @SaCheckPermission("dataquery:manage:edit")
    @PostMapping("/status")
    public R<Void> changeStatus(@RequestBody StatusCmd cmd) {
        manageService.changeStatus(cmd.id(), cmd.status());
        return R.ok();
    }

    @SaCheckPermission("dataquery:manage:remove")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody IdCmd cmd) {
        manageService.delete(cmd.id());
        return R.ok();
    }

    @SaCheckPermission("dataquery:manage:list")
    @GetMapping("/logs")
    public TableDataInfo<QueryLogVO> logs(@RequestParam String id,
                                          @RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<QueryLogVO> result = manageService.logs(id, pageNum, pageSize);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    /** 返回公开查询链接（相对路径，前端按当前 origin 拼绝对地址后新窗口打开） */
    @SaCheckPermission("dataquery:manage:list")
    @GetMapping("/open-link/{id}")
    public R<String> openLink(@PathVariable String id) {
        // 20261116-chenweihua：必须用两参 R.ok(msg, data)。单参 R.ok(String)
        // 在本项目 R 类型里绑定到「消息」重载，值会落到 msg、data 为 null，
        // 前端拼出来就是 `${origin}null`（实测表现为公开页 404/401）。
        return R.ok("操作成功", manageService.openLink(id));
    }

    private static byte[] toBytes(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("请上传电子表格");
        }
        // 全局 multipart 上限是 500MB，表格场景必须自己收紧：20MB 已够 1 万行以内的表格，
        // 再大基本是误传；先判断体积再 getBytes，避免把超大文件整体读进堆内存。
        if (file.getSize() > DataQueryCodes.MAX_UPLOAD_BYTES) {
            throw new ServiceException("表格文件不能超过 20MB，请拆分后再上传", DataQueryCodes.BAD_REQUEST);
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new ServiceException("读取上传文件失败，请重试");
        }
    }

    private static String fileName(MultipartFile file) {
        return file == null ? null : file.getOriginalFilename();
    }
}
