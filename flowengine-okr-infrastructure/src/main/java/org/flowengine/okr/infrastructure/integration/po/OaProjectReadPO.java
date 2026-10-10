package org.flowengine.okr.infrastructure.integration.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 项目表只读投影（fe_oa_project）。
 *
 * <p>20261010-chenweihua：方案 v3.1 §1.2 P3 决策 —— OKR 只读直连 fe_oa_project，
 * 不经 Controller。本 PO 是 OKR 域对该表的唯一触点。
 *
 * <p><b>为什么只读</b>：OKR 只需项目名称/编号/进度/状态做展示，不写项目。
 * 「只读」在这里是约定而非技术限制，因此把 PO 放在 integration 包并命名为 Read 语义，
 * 保证评审时能一眼看出它不该被写路径使用。
 *
 * <p><b>F10 教训</b>：字段类型全部按实测 DDL，<b>不照抄现有 ProjectPO</b>——
 * C 套那个 PO 有 10 个幻觉字段（含不存在的 okr_target）。实测要点：
 * id 是 bigint（不是 String）；manager_id 是 varchar（不是 bigint）；
 * parent_id/root_id/del_flag 均为 varchar；start_date/end_date 是 date 而非 timestamp。
 */
@Data
@Accessors(chain = true)
@TableName("fe_oa_project")
public class OaProjectReadPO {

    /** 实测为 bigint，故用 Long；OKR 侧 project_id 也据此定为 bigint */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String projectNo;

    private String projectName;

    /** 项目进度 0-100，只读展示，绝不参与 KR 评分 */
    private Integer progress;

    private String status;

    /** 实测为 varchar，不是 bigint —— 项目域此处类型不规范，网关侧自行吸收 */
    private String managerId;

    private LocalDate startDate;

    private LocalDate endDate;

    private BigDecimal budget;

    /** 供选择器「无关键词时返回最新若干条」排序用 */
    private LocalDateTime createTime;

    /** 逻辑删除标记：varchar '0'/'2' */
    private String delFlag;
}
