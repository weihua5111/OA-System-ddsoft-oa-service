package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 培训记录快照新增/修改入参（契约 05 卷 §5.1 桥接 training / 附录 A.30，owner 档）。
 * 20261116-chenweihua：score 缺省 0；certified 缺省 false；date 为 yyyy-MM-dd 文本（可空）。
 */
@Data
public class PartnerTrainingCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴名称（必填） */
    private String partner;

    /** 课程名称（必填） */
    private String course;

    /** 考试得分（缺省 0） */
    private BigDecimal score;

    /** 是否已认证（缺省 false） */
    private Boolean certified;

    /** 培训日期 yyyy-MM-dd（可空） */
    private String date;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}