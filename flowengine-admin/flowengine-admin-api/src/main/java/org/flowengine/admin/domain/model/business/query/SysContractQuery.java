package org.flowengine.admin.domain.model.business.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.util.List;

/**
 * 合同列表查询条件
 *
 * 20261104-chenweihua 只承载筛选条件、不含业务判断（规范：Query/DTO 为纯数据）。
 * 字段名与前端 GET /system/contract/list 的 query 参数逐一对应，Spring 直接按属性名绑定，
 * 因此不需要 @JsonAlias；前端 ContractQuery 里多余的键由绑定时自然忽略。
 */
@Data
@Accessors(chain = true)
public class SysContractQuery {

    /** 标题/编号/甲方/乙方 四合一模糊 */
    private String keyword;

    private String name;
    private String no;

    /** 合同类型：1 采购 2 劳务 3 保密协议 4 其他 */
    private String type;

    /** 合同状态：0 草稿 ~ 5 已归档，取值见 SysContractInfo 常量 */
    private String status;

    /** 收付类型：1 收款 2 付款 */
    private String paymentType;

    private String partyA;
    private String partyB;

    /**
     * 所属项目ID（对应 sys_contract_info.belong_project）。
     *
     * 20261104-chenweihua 项目详情页的合同 Tab 靠它做隔离：前端一直传 belongProject，
     * 而这个字段此前不存在，条件被静默丢弃，于是每个项目都显示全部合同。
     */
    private String belongProject;

    /** 负责人用户ID（库里 principal 是 bigint，故用 Long，避免 varchar=bigint 的比较错配） */
    private Long principalId;

    /** 签订日期区间（闭区间，前端传 yyyy-MM-dd） */
    private LocalDate signTimeStart;
    private LocalDate signTimeEnd;

    /** 只看我创建：前端传 Y */
    private String createByMe;

    /** 只看我参与（参与人/抄送人/负责人任一）：前端传 Y */
    private String isJoin;

    /**
     * 当前登录用户ID：createByMe / isJoin 需要它拼存在性子查询。
     *
     * 20261104-chenweihua 由应用层从登录态写入，不接受前端传参 —— 否则任何人都能
     * 通过 ?createByMe=Y&currentUserId=别人 窥探他人的合同。
     */
    private Long currentUserId;

    /** 限定合同ID集合：合同首页卡片下钻、子合同列表等场景由应用层填充 */
    private List<Long> contractIds;

    /** 分页：与前端 api.ts 的 pageNum/pageSize 同名 */
    private Integer pageNum;
    private Integer pageSize;

    /** 不分页上限（导出用）：规范禁止无上限全表拉取 */
    private Integer limit;
}
