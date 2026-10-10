package org.flowengine.okr.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 周期创建/更新入参。
 * 20261010-chenweihua：HTTP 边界用独立命令对象而非直接绑领域实体——
 * 规范 §5.2 允许直接绑实体（存量口径），但周期有「创建」与「更新」两套字段集，
 * 用同一个实体承载会让「更新时哪些字段必填」无法表达。
 */
@Data
public class CycleCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String cycleName;

    private String cycleCode;

    private String cycleType;

    private LocalDate startDate;

    private LocalDate endDate;

    private Long deptId;

    private String remark;
}
