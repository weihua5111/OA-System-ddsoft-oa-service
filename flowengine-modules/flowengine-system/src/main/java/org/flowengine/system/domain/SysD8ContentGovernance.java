package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** D8 内容治理记录：文章/栏目/轮播/公告的草稿、审核与发布留痕。 */
@Data
@TableName("sys_d8_content_governance")
public class SysD8ContentGovernance implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String contentType;
    private Long aggregateId;
    private String title;
    private String summary;
    private String tags;
    private String columnCode;
    private String status;
    private String origin;
    private String requestKey;
    private String auditNote;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
