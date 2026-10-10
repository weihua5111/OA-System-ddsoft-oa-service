package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OKR 周期。
 * 20261010-chenweihua：一个周期是 OKR 的时间容器，周期外不允许挂目标。
 *
 * <p>week_count 落库而非每次按起止日现算：周次推算口径一旦调整（比如是否含首周不满一周），
 * 现算会让历史打卡的「第几周」集体漂移，而打卡记录一旦漂移，漏填统计与打卡日历全线错位。
 * 落库后口径与写入当时一致，历史不可变。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>（规范 §5.3 只管增量：新实体禁止挂
 * @TableName/@TableId）。表映射在 infrastructure 侧的 FeOkrCyclePO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeOkrCycle implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String cycleName;

    private String cycleCode;

    /** quarter 季度 / half_year 半年 / year 年度 */
    private String cycleType;

    private LocalDate startDate;

    private LocalDate endDate;

    /** 周期总周数，创建时推算落库 */
    private Integer weekCount;

    /** draft / active / scoring / archived，见 CycleStatusEnum */
    private String status;

    /** 1 当前周期，全局唯一由服务层保证 */
    private String isCurrent;

    private Long deptId;

    private String remark;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
