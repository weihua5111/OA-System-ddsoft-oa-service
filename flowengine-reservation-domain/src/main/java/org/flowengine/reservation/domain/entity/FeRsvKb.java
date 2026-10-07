package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库条目。
 * 20261007-chenweihua：对应 fe_rsv_kb。
 *
 * <p><b>价值定位</b>：知识库是让重复问题不再重复处理的唯一载体。
 * 它与「工单记录」的区别在于工单记录是流水（每单不同），
 * 知识库是沉淀（同类问题的标准解法）。不建知识库，工程师每遇一次相同故障都从零排查。
 *
 * <p><b>与故障码挂靠</b>：受理报修时按故障码自动带出历史解法，
 * 用户自助提单前就能看到「这个通常怎么修」，相当一部分工单在提交前就已消解。
 *
 * <p>content 落 text 而非 varchar：处理步骤与图示说明普遍较长，
 * varchar 会在某条内容超长时插入失败，而这类内容恰恰是最需要写的。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_kb")
public class FeRsvKb implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String title;

    /** 关联故障分类；为空表示通用知识（如操作规范、账号问题） */
    private Long faultCodeId;

    /** 正文，支持富文本 */
    private String content;

    /**
     * 标签 JSON，如 {@code ["打印","日常维护"]}，供按标签检索。
     * 不做标签表：标签只是辅助检索维度，不需要独立管理、权限与统计，
     * 拆表带来的关联成本高于收益。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String tags;

    private Integer viewCount;

    /** 有帮助的次数。用「有用/无用」而非评分：工程师给不出有意义的星级，但能答出「有没有用」 */
    private Integer helpfulCount;

    private String status;

    private String remark;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}