package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * POS 导入记录新增/修改入参（契约 04 卷通用资源 posImport / 附录 A.54，owner 档）。
 * 20261116-chenweihua：totalRows/successRows/errorRows/status/importTime/parseNote
 * 由 import 动作回写，通用修改只收 partnerId/period/fileName/remark（运维修正口径）。
 */
@Data
public class PartnerPosImportCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴 id（必填） */
    private Long partnerId;

    /** 期间 yyyy-MM（必填） */
    private String period;

    /** 文件名（必填，import 动作校验 .csv 后缀） */
    private String fileName;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}