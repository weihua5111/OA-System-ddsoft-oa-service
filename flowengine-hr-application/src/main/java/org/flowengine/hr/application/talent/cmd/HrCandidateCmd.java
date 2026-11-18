package org.flowengine.hr.application.talent.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;

/**
 * 候选人新增/修改入参（前端 HrCandidate，types/api/hr/talent.ts L30-41）。
 * 20261117-chenweihua：blacklistHit 服务端按当前 P0 黑名单即时计算（candidate.vue resolveCandidate
 * 「不吃模型残留旧标记」口径），不接受入参；talentId 沉淀人才库归 T5 专用端点，通用 CRUD 不写；
 * createTime 落公共列由审计承接；tags JSON 整块透传（缺省 []）；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrCandidateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 候选人姓名（创建必填） */
    private String name;

    /** 手机号（11 位大陆手机号，黑名单命中比对键，全库唯一去重） */
    private String phone;

    /** 邮箱（格式门 + 全库唯一去重） */
    private String email;

    /** 来源渠道（种子中文枚举白名单）：内推 / 猎头 / 招聘网站 / 校园招聘 */
    private String channel;

    /** 标签数组 JSON 文本（契约 tags string[]），整块透传（缺省 []） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String tags;

    /** 简历附件地址（空串=未上传，原样存取不转 null） */
    private String resumeUrl;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
