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
 * 培训报名（表 hr_training_enrollment，V20261117_11）。
 * 20261117-chenweihua：计划×课程×员工；防重口径为三键唯一 (plan_id, course_id, user_id)
 * WHERE del_flag='0' 部分唯一索引库级兜底（需求说明 (plan_id,user_id) 措辞与冻结种子
 * 「同人同计划 3 门课」冲突，以种子为准，见 V20261117_11 头注释差异 1）；
 * 状态机 enrolled/attended/completed/cancelled；completed 沉淀学分证书（credits=课程学分，
 * 非完成态 0），培训档案 creditsSum 消费由应用层；本人自助报名/查看页面/接口侧强制本人。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_training_enrollment")
public class HrTrainingEnrollment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属培训计划 hr_training_plan.id（契约 planId；防重唯一索引首列承接 plan_id 查询） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 报名课程 hr_course.id（契约 courseId；须在计划 course_ids 清单内由应用层校验） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long courseId;

    /** 报名员工 sys_user.user_id（契约 userId；本人自助报名/查看页面/接口侧强制本人） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 状态机（契约逐字）：enrolled 已报名 / attended 已参训 / completed 已完成 / cancelled 已取消 */
    private String status;

    /** 考核成绩（百分数 0~100，契约 score；非完成态 0） */
    private BigDecimal score;

    /** 获得学分（契约 credits；completed=课程学分，非完成态 0，培训档案 creditsSum 消费） */
    private BigDecimal credits;

    /** 结业证书附件 JSON 文本 [{name, url}]（契约 certificate HrAttachment[]），整块读写；非完成态空数组 [] */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String certificate;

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
