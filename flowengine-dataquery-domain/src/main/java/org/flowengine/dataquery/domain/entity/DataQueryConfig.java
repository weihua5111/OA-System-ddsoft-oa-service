package org.flowengine.dataquery.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.value.ColumnDef;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 数据查询系统配置（表 fe_data_query）。
 *
 * <p>20261116-chenweihua：纯 POJO，不带任何 MyBatis / Jackson 注解 —— 表映射在
 * infrastructure 的 PO，对外形状在 application 的 VO，领域层不感知持久化与序列化。
 */
@Data
@Accessors(chain = true)
public class DataQueryConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 系统名称（公开查询页标题） */
    private String sysName;

    /** logo 地址 */
    private String logoUrl;

    /** 提示文字（公开查询页副标题） */
    private String promptText;

    /** 表头所在行号（1 起）：该行每列文本作为列名 */
    private Integer headerRow;

    /** 数据起始行号（1 起），必须大于表头行 */
    private Integer startRow;

    /** 结果列：决定公开页表格显示哪些列，顺序即展示顺序 */
    private List<ColumnDef> resultColumns = new ArrayList<>();

    /** 查询列：决定公开页生成几个输入框，顺序即 matchKey 拼接顺序 */
    private List<ColumnDef> queryColumns = new ArrayList<>();

    /** 全列快照（不含空表头列），编辑时用于回显可选列 */
    private List<ColumnDef> columnNames = new ArrayList<>();

    /** 可查询次数：0 表示不限 */
    private Integer queryLimit;

    /** 截止时间：null 表示不限 */
    private LocalDateTime deadline;

    /** 1=匿名可查 / 0=需登录 */
    private String anonymousFlag;

    /** 1=启用 / 0=停用 */
    private String status;

    /** 公开查询链接短码 */
    private String accessCode;

    /** 上传的文件名（仅展示，不落原文件） */
    private String fileName;

    /** 入库数据行数 */
    private Integer dataRowCount;

    private String delFlag;

    private String tenantId;

    /** 乐观锁版本号 */
    private Integer version;

    private String remark;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 是否匿名可查（null 按关闭处理，避免误放开） */
    public boolean isAnonymousAllowed() {
        return DataQueryCodes.ANONYMOUS_ON.equals(anonymousFlag);
    }

    /** 是否启用 */
    public boolean isEnabled() {
        return DataQueryCodes.STATUS_ENABLED.equals(status);
    }

    /** 是否不限次数（0 或空） */
    public boolean isUnlimitedQueries() {
        return queryLimit == null || queryLimit <= 0;
    }
}
