package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.OssUploadGateway;
import org.flowengine.workflow.infrastructure.oss.IOssUploadService;
import org.springframework.stereotype.Component;

/**
 * {@link OssUploadGateway} 的 infrastructure 实现（薄委托）。
 *
 * <p>把领域端口转接到 {@link IOssUploadService}（当前唯一实现为
 * {@code LocalOssUploadServiceImpl}，本地磁盘存储）。本类刻意不加 {@code @Primary}：
 * 本仓同类适配器（{@code FlowableEngineGatewayAdapter} 等）一律不加，
 * 按接口类型注入即可被 Spring 唯一匹配。
 *
 * <p><b>薄委托是本类的第一约束</b>：三个参数原样转交，不判空、不 trim、不兜底替换、
 * 不吞异常——底层抛什么就往上抛什么，让 application 层决定如何翻译。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class OssUploadGatewayAdapter implements OssUploadGateway {

    private final IOssUploadService ossUploadService;

    @Override
    public String upload(byte[] data, String path, String fileName) {
        return ossUploadService.upload(data, path, fileName);
    }

    /** {@inheritDoc} 原样转交，不判空、不吞异常。 */
    @Override
    public boolean delete(String path) {
        return ossUploadService.delete(path);
    }
}
