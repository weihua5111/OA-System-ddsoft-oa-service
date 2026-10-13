package org.flowengine.form.application.formdata.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261013-chenweihua: 物理表同步状态 VO
 *
 * <p>🔴 <b>这是前后端联调的冻结契约</b>，前端可直接按本字段开发。</p>
 *
 * <p>对应接口：
 * <ul>
 *   <li>{@code GET /formdata/table/status/{formKey}/{version}}</li>
 *   <li>{@code GET /formdata/table/status/batch?formKeys=fd_1,fd_2&version=1}</li>
 * </ul>
 *
 * @author chenweihua
 */
@Data
public class TableSyncStatusVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 表单 key，如 "fd_6" */
    private String formKey;

    /** 表单版本，从 1 开始 */
    private Integer formVersion;

    /** 物理表名，如 "fe_frm_fd_6_v1"；PENDING 时为 null */
    private String tableName;

    /** PENDING | SYNCING | SUCCESS | FAILED | NOT_REQUIRED */
    private String status;

    /**
     * 失败原因
     *
     * <p>🔴 内容<b>必须包含数据安全说明</b>，前端原样展示给用户：
     * 「物理表同步失败：{根因}。表单内容已保存成功，不受影响。
     * 已存数据会自动降级存入兜底列，不会丢失。」</p>
     */
    private String errorMessage;

    // ==================== 以下为前端提示文案所需，缺一则提示显示不全 ====================

    /** schema 字段总数 */
    private Integer totalFields;

    /** 本次新增列数 */
    private Integer addedFields;

    /** 本次退役列数（字段从表单删除但物理列保留，历史数据不丢） */
    private Integer retiredFields;

    /** 物理表总列数 */
    private Integer totalColumns;

    /** 表内数据行数 */
    private Long recordCount;

    /** 最后更新时间，前端据此算「多久前」 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /**
     * 便捷方法：是否为进行中（前端据此决定要不要继续轮询）
     *
     * <p>⚠️ 这不是数据库字段，是给前端的语义简化。
     * 前端也可以自己按 status 字符串判断，这里给出是为了避免
     * 「每个页面自己写一遍 status 判断」导致的行为不一致。</p>
     */
    public boolean isInProgress() {
        return "PENDING".equals(status) || "SYNCING".equals(status);
    }
}
