package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioCollabOp;
import org.flowengine.studio.domain.model.entity.StudioCollabSnapshot;
import org.flowengine.studio.domain.model.entity.StudioMember;
import org.flowengine.studio.domain.model.entity.StudioShare;

import java.util.List;

/**
 * 协作域持久化端口（成员/分享/操作日志/快照四张表）。
 *
 * <p>2026-12-06 F1 清欠：原 StudioCollabApplicationService 直连 5 个 Mapper，
 * 应用层反向依赖同域基础设施层。查询条件逐字迁移到实现，本接口只表达协作域的持久化语义。
 */
public interface StudioCollabRepository {

    // ---- 成员 ----

    /** 项目+用户定位成员（无则 null）。 */
    StudioMember findMember(String projectId, String userId);

    /** 项目成员总数（含已逻辑删除；首个成员判 owner 用）。 */
    long countMembers(String projectId);

    int insertMember(StudioMember member);

    int updateMember(StudioMember member);

    /** 项目全部成员（是否含已删由调用方按 delFlag 过滤）。 */
    List<StudioMember> listMembers(String projectId);

    // ---- 分享 ----

    /** 令牌哈希定位分享行（无则 null）。 */
    StudioShare findShareByTokenHash(String projectId, String tokenHash);

    /** 项目当前分享行（无则 null）。 */
    StudioShare findShareByProject(String projectId);

    int insertShare(StudioShare share);

    int updateShare(StudioShare share);

    // ---- 操作日志（op 与快照无 del_flag，删项目时物理删）----

    int deleteOpsByProject(String projectId);

    /** 最近 N 条（seq 倒序），房间装载时校正 seen 集用。 */
    List<StudioCollabOp> selectRecentOps(String projectId, int limit);

    /** 序号大于 sinceSeq 的操作（seq 升序），快照回放用。 */
    List<StudioCollabOp> selectOpsAfter(String projectId, long sinceSeq);

    /** (sinceSeq, throughSeq] 的连续操作（seq 升序），增量拉取用。 */
    List<StudioCollabOp> selectOpsRange(String projectId, long sinceSeq, long throughSeq);

    int insertOp(StudioCollabOp op);

    // ---- 快照 ----

    StudioCollabSnapshot findSnapshot(String projectId);

    int deleteSnapshotsByProject(String projectId);

    /** 无则插入、有则整体覆盖（压实写入）。 */
    int upsertSnapshot(StudioCollabSnapshot snapshot);

    // ---- 删项目级联（成员/分享走逻辑删）----

    int logicalDeleteMembersByProject(String projectId);

    int logicalDeleteSharesByProject(String projectId);
}
