package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerCmd;
import org.flowengine.partner.application.cmd.PartnerDuplicateCheckCmd;
import org.flowengine.partner.application.cmd.PartnerMergeCmd;
import org.flowengine.partner.application.cmd.PartnerRoleGradeCmd;
import org.flowengine.partner.application.cmd.PartnerStatusCmd;
import org.flowengine.partner.application.dto.Partner360VO;
import org.flowengine.partner.application.dto.PartnerDuplicateCheckVO;
import org.flowengine.partner.application.dto.PartnerHealthRowDTO;
import org.flowengine.partner.application.dto.PartnerStatsVO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.query.FePartnerQuery;

import java.util.List;

/**
 * 伙伴主档应用服务接口（契约 00 卷命名：FePartner{资源}Service + Impl）。
 * 20261115-chenweihua：P0 垂直切片先落通用 CRUD；
 * 20261116-chenweihua：01 卷尾部 7 个专用端点补齐（360 / stats / status /
 * duplicate-check / merge / role-grade / health，契约 01 卷 §1.2–§1.4）。
 */
public interface FePartnerInfoService {

    /** 分页列表（数据范围按 scope 收敛，pageSize 上限 500） */
    PageResult<FePartner> page(int pageNum, int pageSize, FePartnerQuery query);

    /** 详情，不存在抛「伙伴不存在或已删除」，越权抛 403 */
    FePartner detail(Long id);

    /** 新增，返回主键；编号服务端生成，信用代码唯一 */
    Long create(PartnerCmd cmd);

    /** 修改（乐观锁：version 必带，冲突报固定文案） */
    void update(PartnerCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);

    /** 360 视图：每表一次 selectByPartnerId 聚合（禁止 N+1），主档过 scope 守卫 */
    Partner360VO view360(Long id);

    /** 统计卡片：total/qualified/pending/expiring/amount，默认 scope=mine 收敛 */
    PartnerStatsVO stats(String scope);

    /** 状态流转：reason 必填 + 状态机 + 原因码，写流水 + 角色启停联动 */
    void transitionStatus(PartnerStatusCmd cmd);

    /** 查重：全局不收敛，creditCode 精确 + name 相似度（≥0.8），并集去重 */
    PartnerDuplicateCheckVO duplicateCheck(PartnerDuplicateCheckCmd cmd);

    /** 档案合并：merge 转移+逻辑删 / keep_separate 仅建 relation，两种策略都写流水 */
    void merge(PartnerMergeCmd cmd);

    /** 按角色调级：写 grade_log（只写不改）+ roles[].grade 同步 + 分级流水 */
    void adjustRoleGrade(PartnerRoleGradeCmd cmd);

    /** 健康度：行以 scope 内 engagementMetric 为键，批量加载后内存合成（demo 公式逐字） */
    List<PartnerHealthRowDTO> health(String scope);
}