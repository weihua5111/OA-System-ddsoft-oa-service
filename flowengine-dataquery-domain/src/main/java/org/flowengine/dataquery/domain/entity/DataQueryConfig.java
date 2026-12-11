package org.flowengine.dataquery.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.rule.DeadlineParser;
import org.flowengine.dataquery.domain.value.ColumnDef;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 数据查询系统配置（表 fe_data_query）。
 *
 * <p>：纯 POJO，不带任何 MyBatis / Jackson 注解 —— 表映射在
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

    // ------------------------------------------------------------------ 规则（自应用服务收进）

    /**
     * 乐观锁冲突校验：提交方带了版本且与当前版本不一致即拒绝。
     * 任一方版本为空都跳过（兼容不带版本的旧入口），文案与 412 码逐字保持。
     */
    public void requireVersionMatch(Integer expectedVersion) {
        if (expectedVersion != null && version != null && !Objects.equals(expectedVersion, version)) {
            throw new ServiceException("配置已被他人修改，请刷新后重试", 412);
        }
    }

    /** 表头行 / 开始行是否发生变化（决定要不要按原文件重解析）；入参为 null 视为不改 */
    public boolean isShapeChanged(Integer newHeaderRow, Integer newStartRow) {
        return (newHeaderRow != null && !Objects.equals(newHeaderRow, headerRow))
                || (newStartRow != null && !Objects.equals(newStartRow, startRow));
    }

    /**
     * 应用与文件解析无关的公共字段（patch 新值）：名称 trim、次数 null 落 0、
     * 匿名只有显式 false 才关闭（null 视为放开，沿用存量口径）、截止时间多格式解析。
     */
    public DataQueryConfig applyCommonSettings(String newSysName, String newLogoUrl, String newPromptText,
                                               Integer newQueryLimit, String newDeadline, Boolean newAnonymous) {
        this.sysName = newSysName == null ? null : newSysName.trim();
        this.logoUrl = newLogoUrl;
        this.promptText = newPromptText;
        this.queryLimit = newQueryLimit == null ? 0 : newQueryLimit;
        this.deadline = DeadlineParser.parse(newDeadline);
        this.anonymousFlag = Boolean.FALSE.equals(newAnonymous)
                ? DataQueryCodes.ANONYMOUS_OFF
                : DataQueryCodes.ANONYMOUS_ON;
        return this;
    }

    /** 应用一次表格解析得到的行号口径与三套列（全列快照 / 结果列 / 查询列） */
    public DataQueryConfig applyParseShape(Integer newHeaderRow, Integer newStartRow, List<ColumnDef> columns,
                                           List<ColumnDef> newResultColumns, List<ColumnDef> newQueryColumns) {
        this.headerRow = newHeaderRow;
        this.startRow = newStartRow;
        this.columnNames = columns;
        this.resultColumns = newResultColumns;
        this.queryColumns = newQueryColumns;
        return this;
    }

    /** 创建缺省：启用 / 未删除 / 版本 1；短码、行数、文件名与审计字段由应用层编排后传入 */
    public DataQueryConfig initForCreate(String newAccessCode, int newDataRowCount, String newFileName,
                                         String createBy, LocalDateTime createTime) {
        this.accessCode = newAccessCode;
        this.status = DataQueryCodes.STATUS_ENABLED;
        this.delFlag = "0";
        this.version = 1;
        this.dataRowCount = newDataRowCount;
        this.fileName = newFileName;
        this.createBy = createBy;
        this.createTime = createTime;
        return this;
    }

    /** 仅改配置时列选择必须与库内列快照对得上；快照缺失只能重新上传 */
    public List<ColumnDef> requireColumnSnapshot() {
        if (columnNames == null || columnNames.isEmpty()) {
            throw new ServiceException("原有表格列信息缺失，请重新上传表格", DataQueryCodes.BAD_REQUEST);
        }
        return columnNames;
    }

    /**
     * 查询列是否变更（按列下标顺序比较，列名不参与）。
     * 变更后历史行的 match_key 全部失效，应用层必须整体重算。
     */
    public boolean queryColumnsChanged(List<ColumnDef> resolvedQueryColumns) {
        return !ColumnDef.sameOrder(queryColumns, resolvedQueryColumns);
    }
}
