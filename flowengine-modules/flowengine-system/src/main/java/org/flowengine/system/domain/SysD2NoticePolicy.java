package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * D2-07-01 公告/制度发布与版本：docCode 维度的一行受控记录。
 *
 * <p>表名刻意用 {@code sys_d2_notice_policy} 而不是 {@code sys_notice}：后者是经典 OA 通知公告表
 * （notice_id / notice_title / notice_type …），字段与本实体完全不兼容。两个实体曾同时标注
 * {@code @TableName("sys_notice")}，且迁移用 {@code CREATE TABLE IF NOT EXISTS} 静默跳过已存在的表，
 * 导致 Flyway 建索引时因缺 {@code request_key} 列而失败、应用无法启动。
 */
@Data
@TableName("sys_d2_notice_policy")
public class SysD2NoticePolicy implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long ownerId;
    private String bizKey;
    private String status;
    private String payloadJson;
    private String cardsJson;
    private String requestKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
