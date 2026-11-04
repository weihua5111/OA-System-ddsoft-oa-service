package org.flowengine.admin.application.business.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 合同新增/编辑入参
 *
 * <p>20261104-chenweihua 说明：</p>
 * <ul>
 *   <li>字段命名以前端 {@code src/views/_business/contract/contract/types.ts} 的
 *       {@code ContractSaveRequest} 为唯一契约，不额外造 contractNo/contractName 之类的别名，
 *       避免前后端各维护一套映射表。</li>
 *   <li>日期一律收 {@link LocalDate}。前端日期选择器（NDatePicker）已经输出 ISO 的
 *       {@code yyyy-MM-dd}，若这里收 LocalDateTime 则必须要求前端补时分秒，
 *       少一位就 400，故入参只到「天」，落库时由服务层 {@code atStartOfDay()} 补齐。</li>
 *   <li>参与人/抄送人的姓名、头像由前端选人组件一并带上并做冗余存储，
 *       这样列表与详情渲染不需要再跨表查 sys_user，省掉一次 N+1。</li>
 *   <li>不用 {@code @Valid} 注解校验：本项目统一在应用层手写 if + ServiceException，
 *       校验口径（如金额不能为负、结束日期不早于开始日期）都是业务规则而非格式规则。</li>
 * </ul>
 */
@Data
public class SysContractFormBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键，为空表示新增 */
    private Long id;

    /** 合同编号，为空由后端按 HT+yyyyMMdd+4位流水 生成 */
    private String no;

    /** 合同标题，必填 */
    private String name;

    /** 合同类型：1正式 2临时 3编外 */
    private String type;

    /** 付款类型：1收款 2付款 */
    private String paymentType;

    /** 合同要点 */
    private String gist;

    /** 状态：0草稿 1履行中 2已违约 3已到期 4已完成 5已归档；为空默认草稿 */
    private String status;

    /** 合同开始日期 */
    private LocalDate startTime;

    /** 合同结束日期 */
    private LocalDate endTime;

    /** 合同期限（前端按起止日期算出的天数文本，仅作展示） */
    private String autoTime;

    /** 签署日期 */
    private LocalDate signTime;

    /** 合同金额 */
    private BigDecimal contractMoney;

    /** 已收款金额 */
    private BigDecimal gathering;

    /** 已付款金额 */
    private BigDecimal payment;

    /** 采购来源 */
    private String purchase;

    /** 负责人ID */
    private Long principal;

    /** 负责人姓名（冗余） */
    private String principalName;

    /** 负责人头像（冗余） */
    private String principalImage;

    /** 负责人部门（冗余） */
    private String principalOffice;

    /** 负责人岗位（冗余） */
    private String principalPost;

    /** 所属项目ID */
    private String belongProject;

    /** 父合同ID（子合同才传） */
    private Long parentId;

    private String partyA;
    private String partyB;
    private String partyC;
    private String partyD;

    /** 主要内容（富文本） */
    private String content;

    /** 重要条款（富文本） */
    private String important;

    /** 相关合同JSON字符串，由前端 relatedList 序列化而来 */
    private String related;

    /** 说明备注 */
    private String remark;

    /** 提醒设置 */
    private String reminder;
    private Integer beforeDay;
    private String beforeCautionMember;
    private String beforeNum;
    private String out;
    private String outCautionMember;
    private String outNum;
    private String quality;
    private Integer qualityCount;
    private String qualityUnit;
    private LocalDate qualityStartDate;
    private Integer qualityNum;
    private String qualityMember;
    private String receipt;
    private String verification;

    /** 参与人（member_type=0） */
    private List<MemberItem> contractMember;

    /**
     * 抄送人（member_type=1）。
     * 必须显式钉住 JSON 名：Lombok 生成的访问器是 getCCpersonnel()，
     * Jackson 按 JavaBean 规则推导出的属性名是 "CCpersonnel"（连续两个大写时不改首字母），
     * 与前端字段 cCpersonnel 不匹配；而全局配置关闭了 FAIL_ON_UNKNOWN_PROPERTIES，
     * 不钉名字时该字段会被静默丢弃，表现为「抄送人保存后丢失」且无任何报错。
     */
    @JsonProperty("cCpersonnel")
    private List<MemberItem> cCpersonnel;

    /** 附件（上传阶段只落盘，记录随本表单一起入库） */
    private List<FileItem> fileList;

    /** 收款/付款计划 */
    private List<PlanItem> paymentPlanList;

    /** 子合同 */
    private List<SubItem> subclassList;

    /** 合同参与人/抄送人项 */
    @Data
    public static class MemberItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long userId;
        private String userName;
        private String userImage;
        /** 成员类型：0参与人 1抄送人 2负责人，前端 ContractMember.type */
        private String type;
    }

    /** 合同附件项 */
    @Data
    public static class FileItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String fileName;
        /** 可访问地址，由上传接口返回 */
        private String url;
        /** 存储相对路径，删除磁盘文件时用 */
        private String relativeUrl;
        private Long fileSize;
        private String fileType;
    }

    /**
     * 收付款计划项。
     * id 只在付款计划页逐行保存（savePlan）时有意义：有 id 改该行，无 id 追加一期；
     * 合同表单整体保存走覆盖式（先按合同批删再批插），此时 id 会被忽略。
     */
    @Data
    public static class PlanItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        /** 计划ID：付款计划页逐行保存时带上，为空表示新增一期 */
        private Long id;
        private Integer batchNo;
        private Integer sequenceNo;
        private BigDecimal ratio;
        private BigDecimal amount;
        /** 付款条件，列名 condition（PostgreSQL 非保留字，可直接用） */
        private String condition;
        private String paymentMethod;
        private String acceptanceStandard;
        private String settlementMethod;
        private String accountPeriod;
        private LocalDate taskTime;
        private String reminder;
        private String remarks;
        /** 0未到账 1部分到账 2已到账 */
        private String status;
    }

    /** 子合同项 */
    @Data
    public static class SubItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long contractId;
    }
}
