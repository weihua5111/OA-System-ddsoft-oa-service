package org.flowengine.form.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.form.domain.model.formdata.TableSyncStatus;

import java.time.LocalDateTime;

/**
 * 物理表同步状态
 *
 * <p>存在的意义：建表是异步的，{@code ensurePhysicalTableAsync} 失败只打 WARN，
 * 用户点了保存看到「成功」但表可能根本没建起来。这张表让该状态<b>可被前端轮询</b>。</p>
 *
 * <p>对应表：{@code fe_frm_table_sync_status}（V20261013_02__frm_table_sync_status.sql）</p>
 *
 * <p>列名用 {@code created_time}/{@code updated_time}（不是 create_time），
 * 与 {@link FrmPhysicalTablePO} 及全库 {@code fe_*} 系列保持一致。</p>
 *
 */
@Data
@TableName("fe_frm_table_sync_status")
public class FrmTableSyncStatusPO implements TableSyncStatus {

    /**
     * 主键
     *
     * <p>用雪花（ASSIGN_ID）而非序列 —— 序列在多实例部署下会争用，
     * 且数据库侧没有建 sequence（应用层不依赖它）。</p>
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 表单 key（如 fd_6） */
    private String formKey;

    /** 表单版本（从 1 开始） */
    private Integer formVersion;

    /** 物理表名；PENDING 时为 null */
    private String tableName;

    /**
     * 同步状态
     *
     * <p>类型是 String 而非 {@code PhysicalTableStatus} 枚举：
     * 枚举定义在 application 模块，infrastructure 不应反向依赖它
     * （DDD 依赖方向：infrastructure → domain ← application）。</p>
     */
    private String status;

    /**
     * 失败原因
     *
     * <p>内容必须包含数据安全说明，由 {@code FormTableSyncStatusService} 组装，
     * 不允许直接把裸异常信息透传给用户。</p>
     */
    private String errorMessage;

    // ==================== 以下为前端提示文案所需统计 ====================

    /** schema 字段总数 */
    private Integer totalFields;

    /** 本次新增列数 */
    private Integer addedFields;

    /** 本次退役列数（字段从表单删除但物理列保留） */
    private Integer retiredFields;

    /** 物理表总列数 */
    private Integer totalColumns;

    /** 表内数据行数 */
    private Long recordCount;

    /** 重试次数 */
    private Integer retryCount;

    private String createdBy;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;
}
