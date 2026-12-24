package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.math.BigDecimal; import java.time.LocalDateTime;
@Data @TableName("sys_prompt_skill")
public class SysPromptSkill implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="ps_id",type=IdType.AUTO) private Long psId; private String tenantId; private String code; private String name; private String kind;
    private String version; private String content; private String evalSuite; private String evalStatus; private BigDecimal evalScore;
    private Integer trafficPercent; private String status; private String checksum; private Long approvedBy; private String rolledBackFrom;
    private Long createdBy; private LocalDateTime createdAt; private LocalDateTime updatedAt;
}
