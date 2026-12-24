package org.flowengine.system.controller.system;


import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.validate.QueryGroup;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.domain.bo.SysOssBo;
import org.flowengine.system.domain.vo.SysOssUploadVo;
import org.flowengine.system.domain.vo.SysOssVo;
import org.flowengine.system.service.ISysOssService;
import org.flowengine.system.service.FileGovernanceActionPort;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * 文件上传 控制层
 *
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/resource/oss")
public class SysOssController extends BaseController {

    private final ISysOssService ossService;
    private final FileGovernanceActionPort fileActionPort;

    /**
     * 查询OSS对象存储列表
     */
    @SaCheckPermission("system:oss:list")
    @GetMapping("/list")
    public TableDataInfo<SysOssVo> list(@Validated(QueryGroup.class) SysOssBo bo, PageQuery pageQuery) {
        return ossService.queryPageList(bo, pageQuery);
    }

    /**
     * 查询OSS对象基于id串
     *
     * @param ossIds OSS对象ID串
     */
    @SaCheckPermission("system:oss:query")
    @GetMapping("/listByIds/{ossIds}")
    public R<List<SysOssVo>> listByIds(@NotEmpty(message = "主键不能为空")
                                       @PathVariable Long[] ossIds) {
        List<SysOssVo> list = ossService.listByIds(Arrays.asList(ossIds));
        return R.ok(list);
    }

    /**
     * 上传OSS对象存储
     *
     * @param file 文件
     */
    @SaCheckPermission("system:oss:upload")
    @Log(title = "OSS对象存储", businessType = BusinessType.INSERT)
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<SysOssUploadVo> upload(@RequestPart("file") MultipartFile file) {
        SysOssUploadVo uploadVo = fileActionPort.upload(file, "common");
        return R.ok(uploadVo);
    }

    /**
     * 下载OSS对象
     *
     * @param ossId OSS对象ID
     */
    @SaCheckPermission("system:oss:download")
    @GetMapping("/download/{ossId}")
    public void download(@PathVariable Long ossId, HttpServletResponse response) throws IOException {
        ossService.download(ossId, response);
    }

    /**
     * 删除OSS对象存储
     *
     * @param ossIds OSS对象ID串
     */
    @SaCheckPermission("system:oss:remove")
    @Log(title = "OSS对象存储", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ossIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空")
                          @PathVariable Long[] ossIds) {
        fileActionPort.recycle(ossIds);
        return R.ok();
    }

    /** 回收站列表。 */
    @SaCheckPermission("system:oss:list")
    @GetMapping("/recycle")
    public R<List<org.flowengine.system.domain.vo.SysFileRecycleVo>> recycleList() {
        return R.ok(fileActionPort.listRecycle());
    }

    /** 从回收站恢复。 */
    @SaCheckPermission("system:oss:remove")
    @PutMapping("/recycle/{recycleId}/restore")
    public R<Void> restore(@PathVariable Long recycleId) {
        fileActionPort.restore(recycleId);
        return R.ok();
    }

    /** 彻底清除回收站文件。 */
    @SaCheckPermission("system:oss:remove")
    @DeleteMapping("/recycle/{recycleId}")
    public R<Void> purge(@PathVariable Long recycleId) {
        fileActionPort.purge(recycleId);
        return R.ok();
    }

    /** 查询文件版本历史。 */
    @SaCheckPermission("system:oss:query")
    @GetMapping("/versions/{ossId}")
    public R<List<org.flowengine.system.domain.vo.SysOssVersionVo>> versions(@PathVariable Long ossId) {
        return R.ok(fileActionPort.listVersions(ossId));
    }

}
