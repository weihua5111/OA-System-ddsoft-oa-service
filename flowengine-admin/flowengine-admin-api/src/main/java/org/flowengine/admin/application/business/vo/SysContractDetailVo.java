package org.flowengine.admin.application.business.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 合同详情出参
 *
 * <p>20261104-chenweihua 说明：不继承 {@code SysContractInfo}，而是显式平铺字段 + 嵌套明细，
 * 与本项目既有约定（见 MeetingDetailVO）保持一致。这样做有两个实际收益：</p>
 * <ul>
 *   <li>{@code @TableLogic} 的 delFlag、createBy/updateBy 等审计列不会外泄给前端；</li>
 *   <li>起止时间对外统一为 {@link LocalDate}（前端表单只关心「哪天」），
 *       而库里存的是 timestamp，出参时收敛掉时分秒，前端拿到的值可直接回填日期选择器。</li>
 * </ul>
 */
@Data
public class SysContractDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String no;
    private String name;
    private String type;
    private String paymentType;
    private String gist;
    private String status;

    private LocalDate startTime;
    private LocalDate endTime;
    private LocalDate signTime;
    /** 合同期限天数（列表与详情直接展示，避免前端重复计算） */
    private String autoTime;

    private BigDecimal contractMoney;
    private BigDecimal gathering;
    private BigDecimal payment;

    private String purchase;
    private Long principal;
    private String principalName;
    private String principalImage;
    private String principalOffice;
    private String principalPost;

    private String belongProject;
    private Long parentId;

    private String partyA;
    private String partyB;
    private String partyC;
    private String partyD;

    private String content;
    private String important;
    private String related;
    private String remark;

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

    private LocalDateTime createTime;
    private String createBy;

    /** 参与人 */
    private List<MemberVo> contractMember;

    /**
     * 抄送人，出参名固定为 cCpersonnel（前端 types.ts 用的就是这个名字）。
     *
     * <p>20261104-chenweihua 字段名不能写成 cCpersonnel：JavaBean 规范下
     * Lombok 生成的访问器是 getCCpersonnel()，Jackson 按「前两字母都大写则不改小写」
     * 推导出属性名 CCpersonnel，与字段自身的隐式名 cCpersonnel 不是同一个属性，
     * 于是同一份列表被输出两次（实测 "CCpersonnel":[...],"cCpersonnel":[...]）。
     * 浏览器 JSON.parse 能吞下这种包（两个键名不同，前端读 cCpersonnel 恰好正确），
     * 但 PowerShell / C# 等按大小写不敏感处理属性名的客户端会直接判定为重复键而拒绝解析，
     * 白白翻倍体积，也不该让协议长这样。</p>
     *
     * <p>改成全小写 ccpersonnel 后，字段与访问器隐式名一致（ccpersonnel），
     * 二者合成一个属性，@JsonProperty 再整名改写成 cCpersonnel —— 只输出一个键。</p>
     */
    @JsonProperty("cCpersonnel")
    private List<MemberVo> ccpersonnel;

    /** 负责人（member_type=2），前端负责人区域直接取用 */
    private List<MemberVo> principalList;

    private List<FileVo> fileList;
    private List<PlanVo> paymentPlanList;
    private List<SubVo> subclassList;

    /** 参与人/抄送人出参 */
    @Data
    public static class MemberVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private Long userId;
        private String userName;
        private String userImage;
        /** 与前端 ContractMember.type 对齐（库里列名是 member_type） */
        private String type;
    }

    /** 附件出参 */
    @Data
    public static class FileVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private String fileName;
        private String url;
        private Long fileSize;
        private String fileType;
    }

    /** 收付款计划出参 */
    @Data
    public static class PlanVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long id;
        private Integer batchNo;
        private Integer sequenceNo;
        private BigDecimal ratio;
        private BigDecimal amount;
        private String condition;
        private String paymentMethod;
        private String acceptanceStandard;
        private String settlementMethod;
        private String accountPeriod;
        private LocalDate taskTime;
        private String reminder;
        private String remarks;
        private String status;
    }

    /** 子合同出参 */
    @Data
    public static class SubVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long contractId;
        private String contractName;
    }
}
