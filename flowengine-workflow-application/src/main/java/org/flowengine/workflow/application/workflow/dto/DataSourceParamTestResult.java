package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 数据源参数测试结果DTO
 * 用于返回数据源连接测试结果。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "数据源参数测试结果")
public class DataSourceParamTestResult {
    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "连接耗时(毫秒)")
    private long elapsedMs;

    @Schema(description = "错误信息(失败时返回)")
    private String errorMessage;

    @Schema(description = "数据库版本(成功时返回)")
    private String databaseVersion;

    @Schema(description = "测试消息")
    private String message;

    /**
     * 创建成功结果
     */
    public static DataSourceParamTestResult success(long elapsedMs, String databaseVersion) {
        return new DataSourceParamTestResult(
                true,
                elapsedMs,
                null,
                databaseVersion,
                "数据源连接测试成功"
        );
    }

    /**
     * 创建失败结果
     */
    public static DataSourceParamTestResult failure(long elapsedMs, String errorMessage) {
        return new DataSourceParamTestResult(
                false,
                elapsedMs,
                errorMessage,
                null,
                "数据源连接测试失败"
        );
    }
}