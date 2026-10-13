package org.flowengine.database.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 20261013-chenweihua: 数据编辑审计记录（F3.5）。
 *
 * <h2>🔴 为什么必须记「改前值」</h2>
 * <p>只记改后值等于没审计 —— 数据被误改后无法追溯原始内容，
 * 也就无法「改回去」。本实体强制包含 {@code beforeValue} 与 {@code afterValue}。</p>
 *
 * <p>对应物理表 {@code db_data_audit_log}（由本批次的迁移脚本创建）。</p>
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("db_data_audit_log")
public class DataAuditLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 连接ID */
    private Long connectionId;

    /** 表名 */
    private String tableName;

    /** 操作类型：INSERT / UPDATE / DELETE */
    private String operation;

    /** 主键值（JSON 字符串，如 {@code {"id":123}}） */
    private String pkValues;

    /**
     * 🔴 改前值（JSON 字符串）。UPDATE/DELETE 必填；
     * INSERT 时为空（本来就没有「之前」）。
     */
    private String beforeValue;

    /** 改后值（JSON 字符串）。INSERT/UPDATE 必填；DELETE 为空 */
    private String afterValue;

    /** 实际执行的 SQL */
    private String sqlText;

    /** 操作人 */
    private String operator;

    /** 操作人ID */
    private Long userId;

    /** 来源 IP */
    private String ipAddress;

    /** 是否成功 */
    private Integer success;

    /** 失败原因 */
    private String errorMessage;

    /** 创建时间 */
    private Date createTime;

    /**
     * 20261013-chenweihua: 构建成功审计记录。
     */
    public static DataAuditLog success(Long connectionId, String tableName, String operation,
                                       String pkValues, String beforeValue, String afterValue,
                                       String sqlText, Long userId, String operator, String ip) {
        DataAuditLog log = new DataAuditLog();
        log.setConnectionId(connectionId);
        log.setTableName(tableName);
        log.setOperation(operation);
        log.setPkValues(pkValues);
        log.setBeforeValue(beforeValue);
        log.setAfterValue(afterValue);
        log.setSqlText(sqlText);
        log.setUserId(userId);
        log.setOperator(operator);
        log.setIpAddress(ip);
        log.setSuccess(1);
        log.setCreateTime(new Date());
        return log;
    }

    /**
     * 20261013-chenweihua: 构建失败审计记录。
     *
     * <p>⚠️ 失败也要落审计：批量回滚场景下「谁试图改了什么但没改成」
     * 恰恰是最需要留痕的信息。</p>
     */
    public static DataAuditLog failure(Long connectionId, String tableName, String operation,
                                       String pkValues, String sqlText, Long userId,
                                       String operator, String ip, String errorMessage) {
        DataAuditLog log = new DataAuditLog();
        log.setConnectionId(connectionId);
        log.setTableName(tableName);
        log.setOperation(operation);
        log.setPkValues(pkValues);
        log.setSqlText(sqlText);
        log.setUserId(userId);
        log.setOperator(operator);
        log.setIpAddress(ip);
        log.setSuccess(0);
        log.setErrorMessage(errorMessage);
        log.setCreateTime(new Date());
        return log;
    }
}