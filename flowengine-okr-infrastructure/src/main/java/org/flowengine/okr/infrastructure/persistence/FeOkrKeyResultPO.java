package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261010-chenweihua
 * OKR 关键结果 KR持久化对象（fe_okr_key_result）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §5.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_key_result")
public class FeOkrKeyResultPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long objectiveId;

    private Long cycleId;

    private String krNo;

    private String title;

    private String description;

    /** KR 附件 JSON 数组，列名 attach_json（20261110-chenweihua 新增，与目标同构） */
    @TableField("attach_json")
    private String attachJson;

    private String metricType;

    private String krType;

    private String direction;

    private String unit;

    private BigDecimal startValue;

    private BigDecimal targetValue;

    private BigDecimal currentValue;

    private Long ownerId;

    private Long deptId;

    private BigDecimal weight;

    private String confidence;

    private Integer progress;

    private BigDecimal score;

    private String status;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
