package org.flowengine.common.core.file;

/**
 * 20261123-chenweihua：文件"业务确认"标记端口。
 *
 * <p>存在的原因：文件统一入口（{@code POST /admin/file_upload/direct}）只负责落盘 + 写
 * {@code fe_file_manager}，业务登记（流程附件、任务附件、印章、图标、合同、轮播图）
 * 是第二次调用。两步之间第二次失败就会留下"没有任何业务引用"的孤儿文件。</p>
 *
 * <p>实现放在 {@code flowengine-filemanager-application}（它才有 {@code fe_file_manager} 的写权限），
 * 使用方通过 {@code ObjectProvider<FileReferenceMarker>} 可选注入——workflow/admin 等模块
 * 不因此新增对 filemanager 的模块依赖，也不产生循环依赖。没有该 Bean 时（例如模块被单独拉起）
 * 直接跳过标记，不影响业务主流程。</p>
 */
public interface FileReferenceMarker {

    /**
     * 业务登记成功，把文件从"临时态"转为"已确认"。
     *
     * @param fileHref 统一入口返回的 fileHref，带不带前导斜杠都可以
     * @return 命中的行数；0 表示该文件不是统一入口上传的（例如历史数据），属正常情况
     */
    int markReferenced(String fileHref);
}
