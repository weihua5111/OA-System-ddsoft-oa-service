package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 台账配置领域模型 - 对应 fe_wf_ledger_config 表
 * <p>
 * 字段与 {@code FlowLedgerConfigPO} 逐字同名同序，含非规范拼写不做改名。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowLedgerConfig {

    /** 主键 */
    private Long id;

    /** 配置ID */
    private String configId;

    /** 流程ID */
    private String flowId;

    /** 流程版本号：台账配置按 (flow_id, proc_version) 唯一 */
    private Integer procVersion;

    /** 流程名称 */
    private String flowName;

    /** 配置名称 */
    private String name;

    /** 数据源类型: 1-SQL, 2-API */
    private Integer dataSourceType;

    /** 数据源SQL或API地址 */
    private String dataSource;

    /** 表单字段映射JSON */
    private String fieldMapping;

    /** 台账页面URL */
    private String url;

    /** 台账URL */
    private String ledgerUrl;

    /** 是否启用: 0-禁用, 1-启用 */
    private Integer enabled;

    /** 默认每页条数 */
    private Integer pageSize;

    /** 可查看全部数据人员(JSON) */
    private String viewAllUsers;

    /** 可导出全部数据人员(JSON) */
    private String exportAllUsers;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
