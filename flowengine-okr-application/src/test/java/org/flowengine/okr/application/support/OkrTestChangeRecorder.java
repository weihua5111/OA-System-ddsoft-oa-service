package org.flowengine.okr.application.support;

import org.flowengine.okr.application.service.ChangeLogApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.repository.FeOkrChangeLogRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * 测试用留痕装置：内存版留痕库 + <b>真实</b>的 {@link OkrChangeRecorder}。
 *
 * <p>20261106-chenweihua：自动留痕接进 6 个应用服务后，每个服务的构造参数都多了一个留痕器。
 * 用 Mockito 打桩会把「留痕器到底记了几条、记了什么」这件事也一起 mock 掉——那是本次改动
 * 唯一需要验证的行为，mock 掉就等于测了个寂寞。这里用真实留痕器 + 内存库，
 * 让断言能直接落在写出来的留痕行上（规范：单测不连真实库，但也不 mock 被测行为）。
 *
 * <p>操作人取自登录态，单测环境没有会话，留痕器会走「取不到就记系统」的分支——
 * 这正是要覆盖的分支之一，所以不必为它准备登录上下文。
 */
public final class OkrTestChangeRecorder {

    private final InMemoryChangeLogRepository repository = new InMemoryChangeLogRepository();
    private final OkrChangeRecorder recorder;

    public OkrTestChangeRecorder() {
        this.recorder = new OkrChangeRecorder(new ChangeLogApplicationService(repository));
    }

    /** 交给被测服务的留痕器 */
    public OkrChangeRecorder recorder() {
        return recorder;
    }

    /** 内存留痕库（需要直接塞数据时用，如 ChangeLog 自身的查询测试） */
    public InMemoryChangeLogRepository repository() {
        return repository;
    }

    /** 全部留痕行，按写入顺序 */
    public List<FeOkrChangeLog> rows() {
        return List.copyOf(repository.rows);
    }

    /**
     * 清空已记录的留痕。
     * 用于「前置动作做完，只断言这一步」的测试：不清空就得去数前面留了几行，
     * 那种断言会在别的用例改动前置流程时莫名失败。
     */
    public void clear() {
        repository.rows.clear();
    }

    /** 某个被改对象的留痕行，按写入顺序 */
    public List<FeOkrChangeLog> rowsFor(String targetType, Long targetId) {
        return repository.rows.stream()
                .filter(r -> targetType.equals(r.getTargetType()) && targetId.equals(r.getTargetId()))
                .toList();
    }

    /** 某次留痕的字段名，用于断言「改了哪个字段记了哪条」 */
    public List<String> fields(String targetType, Long targetId) {
        return rowsFor(targetType, targetId).stream().map(FeOkrChangeLog::getFieldName).toList();
    }

    /**
     * 内存版留痕库。
     * 只做「存进去、按条件取出来」，不模拟排序与分页语义——被测代码不依赖它们的实现细节。
     */
    public static final class InMemoryChangeLogRepository implements FeOkrChangeLogRepository {

        /** 写入顺序保存，断言按顺序取 */
        final List<FeOkrChangeLog> rows = new ArrayList<>();

        /** 直接塞一条（查询类测试需要预置数据时用） */
        public void store(FeOkrChangeLog changeLog) {
            rows.add(changeLog);
        }

        /**
         * 已写入的留痕行。
         * 跨包的使用方只能通过本方法取，字段本身保持包内可见——测试装置最怕的
         * 是被调用方随手改内部状态，改出一条「测试通过但行为没被验证」的断言。
         */
        public List<FeOkrChangeLog> saved() {
            return List.copyOf(rows);
        }

        @Override
        public List<FeOkrChangeLog> selectByTarget(String targetType, Long targetId) {
            return rows.stream()
                    .filter(r -> targetType.equals(r.getTargetType()) && targetId.equals(r.getTargetId()))
                    .toList();
        }

        @Override
        public List<FeOkrChangeLog> selectByCycleId(Long cycleId) {
            return rows.stream().filter(r -> cycleId.equals(r.getCycleId())).toList();
        }

        @Override
        public PageResult<FeOkrChangeLog> selectPage(int pageNum, int pageSize, Long cycleId,
                                                    String targetType, Long targetId, String action) {
            return PageResult.of(rows, rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrChangeLog changeLog) {
            changeLog.setId((long) (rows.size() + 1000));
            rows.add(changeLog);
            return changeLog.getId();
        }
    }
}
