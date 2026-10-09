package org.flowengine.reservation.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 服务定义（五形态合一的核心表）。
 * 20261007-chenweihua：对应 fe_rsv_service，是整个预约系统的配置根——
 * 门户决定「长什么样」，本表决定「有哪些环节、要花多久、谁能约」。
 *
 * <p><b>五形态合一</b>：booking/signup/workorder/repair/onsite 五种业务形态不各建一张表，
 * 而是同一张 fe_rsv_service 加一个 bizForm 字段。差异只体现在配置数据上
 * （开关组合、时段模型、派单方式、凭证类型），不体现为代码分支。
 * 新增一种形态时只加数据不改代码，这是本系统最核心的设计取舍。
 *
 * <p><b>九个 need_* 环节开关</b>对应 18 态状态机的环节短路条件。
 * 这里刻意存成九个独立列而非一个 jsonb：它们是最高频的判断（每次状态流转都要读），
 * 独立列可建索引、可被 SQL 直接过滤；合成 jsonb 则每次都要解包，
 * 且「哪些环节必开」这类约束会从数据库层丢失到应用层。
 */
@Data
@Accessors(chain = true)
public class FeRsvService implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属场景 ID，一个场景（如「园区访客」）下可挂多个服务 */
    private Long sceneId;

    /**
     * 父服务 ID，0 表示顶级服务（P2-6 服务树）。
     *
     * <p>与 sceneId 是两个正交的维度：sceneId 是「这个服务属于哪个业务场景」，
     * parentId 是「这个服务在展示上挂在哪个分类下」。同一场景下的服务可以有分类层级，
     * 不同场景的服务也不会因为分类树串在一起。
     */
    private Long parentId;

    /**
     * 分类路径，形如 {@code /1/12/120/}（首尾都带斜杠，段是父链上的 id）。
     *
     * <p>冗余存祖先链而不是只存 parentId 再递归：广场页「看某分类下的全部服务」
     * 是高频查询，一次前缀匹配就够；只靠 parentId 要递归自连接，层级越深越慢。
     *
     * <p><b>用 id 而不是名称拼</b>：名称会被运营改，一改存量行的路径就全错；
     * id 不变，路径天然稳定。代价是要看路径含义得再查一次名字，
     * 但名字是给人看的低频需求，路径是给查询用的高频需求。
     *
     * <p><b>首尾都带斜杠</b>：让前缀查询能直接写 {@code like '/1/12/%'}。
     * 若写成 {@code 1/12}，查 {@code /1} 会连 {@code /12} 一起匹配进来。
     */
    private String categoryPath;

    /** 服务编码（同一场景内唯一，作为业务侧调用标识） */
    private String code;

    /** 服务名称 */
    private String name;

    /** 副标题，服务列表卡片上的一句话说明 */
    private String subTitle;

    /** 服务类型（人/物品/场地等，决定预约对象的展示形态） */
    private String serviceType;

    /** 封面图（存素材 ID，与项目文件模块一致用 bigint 而非 url 字符串） */
    private Long cover;

    /** 简介 */
    private String summary;

    /** 详情富文本 */
    private String content;

    /** 时段模型：fixed_session 固定场次 / rolling 滚动时段 / date_only 仅按日期，详见 SlotModelEnum */
    private String slotModel;

    /** 服务时长（分钟），用于校验预约时段是否越界 */
    private Integer durationMin;

    /** 缓冲时长（分钟），上一个服务结束到下一个可开始的间隔，做资源腾挪时间 */
    private Integer bufferMin;

    /** 滚动时段模式下相邻可约时段的间隔（分钟） */
    private Integer slotIntervalMin;

    /** 默认容量，滚动/号源模式下作为时段初始名额；固定场次模式以时段规则为准 */
    private Integer capacity;

    /** 地点类型：offline 线下 / online 线上 */
    private String placeType;

    /** 线下地址 */
    private String address;

    // ===== 三段表单（只存 ID，定义在 fe_rsv_form_def）=====

    /** 申请表单定义 ID：用户下单时填的表单 */
    private Long formApplyId;

    /** 服务表单定义 ID：服务提供方执行时填的表单 */
    private Long formServiceId;

    /** 评价表单定义 ID：服务完成后用户填的表单 */
    private Long formReviewId;

    // ===== 九个环节开关（18 态状态机的短路条件）=====

    /** 是否需要受理：关闭后下单即完成，省去受理环节 */
    private String needAccept;

    /** 是否需要派单：关闭后由固定资源直接承接 */
    private String needDispatch;

    /** 是否需要服务方确认 */
    private String needProviderConfirm;

    /** 是否需要申请人确认（如双人到场） */
    private String needApplicantConfirm;

    /** 是否需要服务方填服务表单 */
    private String needServiceForm;

    /** 是否需要开始（到场/开始服务）动作 */
    private String needStart;

    /** 是否需要完成动作 */
    private String needFinish;

    /** 是否需要结果确认（服务方提交结果后由用户确认） */
    private String needResultConfirm;

    /** 是否需要评价 */
    private String needReview;

    // ===== 派单与流程 =====

    /** 派单方式：none 不派单 / manual 手动 / auto 自动 / pool 抢单池 */
    private String dispatchMode;

    /** 绑定的流程模板 ID（走 BPMN 时用；纯内核形态可为空） */
    private Long flowTemplateId;

    /**
     * 可见范围 JSON：指定哪些部门/角色/个人可见，空表示全员可见。
     * 落 jsonb 而非独立关联表：可见范围的判定只做「能不能看到」的粗筛，
     * 不需要按范围检索，且范围结构（部门树/角色/个人）随业务演进。
     */
    private String visibleScope;

    /** 是否需要审批：走审批流的形态（如用章申请）打开 */
    private String needApproval;

    /** 业务形态 booking/signup/workorder/repair/onsite，五系统合一的归口字段 */
    private String bizForm;

    /** 归属门户 ID，为空表示回落到该 bizForm 的形态默认门户 */
    private Long portalId;

    /** 数据范围：ALL 全公司 / DEPT 本部门及下级 / SERVICE 仅本服务相关 */
    private String dataScope;

    /** 主办人是否可修改配置：为否则服务一经发布配置即锁定，防中途改规则导致已下单不可执行 */
    private String hostCanModify;

    /** 退款规则：full 全额 / partial 部分 / none 不退 */
    private String refundRule;

    /**
     * 支付金额。
     * 用 BigDecimal 而非 double：金额用浮点数表示会出现 0.1+0.2≠0.3 这类误差，
     * 对账时必然对不上，这是金融场景的常识性红线。
     */
    private BigDecimal payAmount;

    /** 凭证类型：访客通行码 / 报名电子票 / 服务核销码，详见 CredentialTypeEnum */
    private String credentialType;

    /** 服务状态：draft 草稿 / published 已发布 / offline 已下架 */
    private String status;

    /**
     * 乐观锁版本号。
     * 服务配置是「发布后即对大量用户生效」的共享资源，并发改配置若用「读-改-写」必然丢更新：
     * 两人同时改预约规则时，后保存的人会把前一个人的改动整体覆盖掉，且没有任何提示。
     */
    private Integer version;

    /** 排序号，列表页按此升序 */
    private Integer sort;

    /**
     * 逻辑删除标记。
     * 刻意不加 @TableLogic：本项目的 MybatisPlusConfig 手工创建 SqlSessionFactory，
     * 全局 logic-delete-field 配置未必被 MP 自动装配读取，@TableLogic 行为不确定。
     * 改为在 Repository 层用 LambdaWrapper 显式处理，与门户配置同一约定。
     */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
