package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 竞争对手命令对象。
 * 20261026-chenweihua：只承载业务列，审计列由服务端维护，前端提交一律忽略。
 */
@Data
public class CompetitorCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 竞争对手编号，留空由服务端按雪花 id 生成 */
    private String competitorNo;

    /** 竞争对手名称 */
    private String competitorName;

    /** 官网地址 */
    private String website;

    /** 所属行业 */
    private String industry;

    /** 企业规模 */
    private String scale;

    /** 省份 */
    private String province;

    /** 城市 */
    private String city;

    /** 公司简介 */
    private String companyIntro;

    /** 对方优势 */
    private String advantage;

    /** 对方劣势 */
    private String disadvantage;

    /** 应对策略 */
    private String strategy;

    /** 负责人 id，可空：竞争对手情报默认全员共享 */
    private Long ownerId;

    /** 负责人姓名 */
    private String ownerName;

    /** 归属部门 */
    private Long deptId;

    /** 备注 */
    private String remark;
}
