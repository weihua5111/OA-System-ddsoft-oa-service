package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 外部申请人（非员工）。
 * 20261007-chenweihua：访客、患者、市民都不是本单位员工，把他们写进 sys_user
 * 会污染组织架构（出现在通讯录、可被分配到内部流程），且离职/清理成本极高。
 * 独立建模后订单只存 external_applicant_id，两边用 applicant_type 区分。
 *
 * <p>手机号是外部人员的稳定标识，故唯一约束建在 mobile 上；
 * id_no 属敏感信息，落库加密、对外脱敏，任何 VO 都不回传原值。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_external_applicant")
public class FeRsvExternalApplicant implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;
    private String mobile;

    /** id_card 身份证 / passport 护照 / other 其他 */
    private String idType;

    private String idNo;
    private String company;

    /** portal 门户自助 / admin 后台代录 */
    private String source;

    private String status;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
