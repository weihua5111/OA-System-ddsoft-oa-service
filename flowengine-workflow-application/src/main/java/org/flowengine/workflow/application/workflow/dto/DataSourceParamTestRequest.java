package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 数据源参数测试请求DTO
 * 用于保存并测试数据源连接参数
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "数据源参数测试请求")
public class DataSourceParamTestRequest {
    @Schema(description = "流程定义ID")
    @NotBlank(message = "流程定义ID不能为空")
    private String procId;

    @Schema(description = "数据源类型 mysql/postgresql/oracle/sqlserver")
    @NotBlank(message = "数据源类型不能为空")
    private String dbType;

    @Schema(description = "数据源地址")
    @NotBlank(message = "数据源地址不能为空")
    private String host;

    @Schema(description = "数据源端口")
    @NotNull(message = "数据源端口不能为空")
    private Integer port;

    @Schema(description = "数据库名称")
    @NotBlank(message = "数据库名称不能为空")
    private String databaseName;

    @Schema(description = "用户名")
    @NotBlank(message = "用户名不能为空")
    private String username;

    @Schema(description = "密码")
    @NotBlank(message = "密码不能为空")
    private String password;

    @Schema(description = "额外参数(JSON格式)")
    private String extraParams;
}