package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.DataSourceParamTestRequest;
import org.flowengine.workflow.application.workflow.dto.DataSourceParamTestResult;
import org.flowengine.workflow.domain.gateway.DataSourceProbeGateway;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 数据源参数服务
 * 提供数据源连接测试功能
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class DataSourceParamService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DataSourceParamService.class);

    /**
     * 数据源探测网关（domain 端口）。
     *
     * 20261015-P1-5b：原先本类直接用 DriverManager 建连、自建 JDBC URL 与驱动类名，
     * 属架构审计 P1-5 点名的「应用层持有 JDBC 连接细节」。现改为依赖 domain 端口，
     * 连接细节全部下移到 infrastructure 适配器；本类只负责「翻译请求 → 调端口 → 翻译结果」。
     */
    private final DataSourceProbeGateway dataSourceProbeGateway;

    /**
     * 测试数据源连接
     *
     * @param request 数据源参数请求
     * @return 测试结果
     */
    public DataSourceParamTestResult testConnection(DataSourceParamTestRequest request) {
        log.info("测试数据源连接: procId={}, dbType={}, host={}, port={}, database={}",
                request.getProcId(), request.getDbType(), request.getHost(), request.getPort(), request.getDatabaseName());

        Map<String, Object> probeResult = dataSourceProbeGateway.probe(
                request.getDbType(),
                request.getHost(),
                // port 声明为 Integer，可能为 null；原实现直接拆箱传给 String.format，
                // 这里保持「按 0 处理」的等价语义（同样会拼出一个连不上的 URL，进而返回失败结果）
                request.getPort() != null ? request.getPort() : 0,
                request.getDatabaseName(),
                request.getUsername(),
                request.getPassword());

        boolean success = Boolean.TRUE.equals(probeResult.get("success"));
        long elapsedMs = probeResult.get("elapsedMs") instanceof Number n ? n.longValue() : 0L;

        if (success) {
            String databaseVersion = probeResult.get("databaseVersion") instanceof String s ? s : "";
            log.info("数据源连接测试成功: procId={}, elapsedMs={}, version={}",
                    request.getProcId(), elapsedMs, databaseVersion);
            return DataSourceParamTestResult.success(elapsedMs, databaseVersion);
        }

        String errorMessage = probeResult.get("errorMessage") instanceof String s ? s : "数据源测试失败";
        log.error("数据源连接测试失败: procId={}, error={}", request.getProcId(), errorMessage);
        return DataSourceParamTestResult.failure(elapsedMs, errorMessage);
    }
}
