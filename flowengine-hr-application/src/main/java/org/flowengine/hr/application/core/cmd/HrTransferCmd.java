package org.flowengine.hr.application.core.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 异动单新增/修改入参（前端 HrTransfer，core.ts）。
 * 20261117-chenweihua：types/before/after 是 JSON 整块 text String 透传
 * （before/after 映射实体 beforeData/afterData 列，避开 SQL 保留字）；
 * 单据审批字段由服务端维护（创建置 draft）；userId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrTransferCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 异动类型数组 JSON 文本：dept / post / level / salary / otherPost，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String types;

    /** 异动前快照 JSON 文本 {deptId, postId, levelId, salary}（契约 before 字段） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String before;

    /** 异动后快照 JSON 文本 {deptId, postId, levelId, salary}（契约 after 字段） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String after;

    /** 生效日期 yyyy-MM-dd */
    private String effectDate;

    /** 异动原因 */
    private String reason;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}