package org.flowengine.hr.domain.talent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 培训课程（表 hr_course，V20261117_11）。
 * 20261117-chenweihua：类别/讲师/课时/学分（numeric(5,2)，种子整数但 DTO number 允许小数）；
 * completed 报名沉淀学分与证书，培训档案 creditsSum 统计消费由应用层。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_course")
public class HrCourse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 课程名称（契约 name） */
    private String name;

    /** 课程类别（契约 category，种子中文枚举逐字）：通用 / 专业 / 管理 */
    private String category;

    /** 讲师（契约 lecturer） */
    private String lecturer;

    /** 课时（小时，契约 hours；种子整数 2~8，DTO number 允许小数） */
    private BigDecimal hours;

    /** 学分（契约 credits；完成态报名按课程学分沉淀） */
    private BigDecimal credits;

    /** 课程大纲与目标说明（契约 description，长文本，不作查询过滤） */
    private String description;

    /** 课件附件 JSON 文本 [{name, url}]（契约 attachments HrAttachment[]），整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
