package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** D8 统一知识对象：笔记/知识/制度/文档的来源版本、可见范围与过期状态。 */
@Data
@TableName("sys_d8_knowledge_governance")
public class SysD8KnowledgeGovernance implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String knowledgeType;
    private String sourceId;
    private String sourceVersion;
    private String sourceTrace;
    private String visibility;
    private Long ownerId;
    private String title;
    private String aiSummary;
    private String status;
    private LocalDateTime expiryAt;
    private String requestKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
