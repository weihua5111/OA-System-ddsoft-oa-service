package org.flowengine.workflow.domain.gateway;

/**
 * OSS 文件上传网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」。
 * {@code DocumentProcessingService}（Excel 导出）此前直接注入
 * {@code org.flowengine.workflow.infrastructure.oss.IOssUploadService} 产生反向依赖。
 * 本端口把「应用层真正需要的一个上传动作」提升为 domain 端口，由 infrastructure 薄委托适配器实现。
 *
 * <p><b>绞杀者模式：只放当前真正被调用的方法</b>。{@code IOssUploadService} 有 5 个方法，
 * 这里刻意只声明当前唯一被调用点（{@code DocumentProcessingService#exportFlowDataToOss}）用到的
 * 三参上传；后续若其它应用服务需要删除/判存等动作，再按同样方式逐个加进来，
 * 避免端口退化成存储 API 的镜像。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface OssUploadGateway {

    /**
     * 上传文件字节到对象存储，返回访问 URL。
     *
     * <p><b>做什么</b>：把文件字节写到 {@code path} 指定的存储路径并返回可访问 URL。
     * <p><b>不做什么</b>：不判空、不兜底替换、不加日志分支——薄委托，调用契约与底层
     * {@code IOssUploadService#upload(byte[], String, String)} 逐字一致；
     * <b>不吞异常</b>：底层存储失败（如空数据抛 IllegalArgumentException、IO 失败抛 RuntimeException）
     * 按原样向上抛，由 application 层决定如何翻译。
     *
     * @param data     文件字节数据
     * @param path     存储路径
     * @param fileName 原始文件名（用于落盘命名，可为 null，由底层决定默认行为）
     * @return 访问 URL
     */
    String upload(byte[] data, String path, String fileName);

    /**
     * 删除对象存储上的文件。
     *
     * <p><b>做什么</b>：删除 {@code path} 指定的存储对象，返回底层报告的删除结果。
     * <p><b>不做什么</b>：不判空、不兜底、不加日志分支——薄委托，调用契约与底层
     * {@code IOssUploadService#delete(String)} 逐字一致；<b>不吞异常</b>，底层失败按原样上抛。
     *
     * @param path 存储路径
     * @return 底层报告的删除结果（true 表示已删除）
     */
    boolean delete(String path);
}
