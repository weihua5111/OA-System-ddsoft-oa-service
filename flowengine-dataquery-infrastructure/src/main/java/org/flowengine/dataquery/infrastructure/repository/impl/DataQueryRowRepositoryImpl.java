package org.flowengine.dataquery.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.dataquery.domain.entity.DataQueryRow;
import org.flowengine.dataquery.domain.ports.DataQueryRowRepository;
import org.flowengine.dataquery.infrastructure.mapper.DataQueryRowMapper;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryRowPO;
import org.flowengine.dataquery.infrastructure.persistence.converter.DataQueryRowConverter;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

/**
 * 行数据仓储实现。
 *
 * <p>20261116-chenweihua：写入走 MyBatis-Plus 批量通道（{@code Db.saveBatch}，每批 500）。
 * 最初写的是逐行 {@code mapper.insert}，实测 1 万行导入 **103 秒**（每行一次 SQL 往返 +
 * 租户插件/JSONB 处理开销），对「上传后立即入库」的体验是硬伤；批量通道在同一个
 * Spring 事务里 flush，仍是原子写，但把 1 万次往返压成 20 次。
 *
 * <p>为什么不用自定义多行 INSERT：全局租户插件会重写 INSERT 语句，多行 VALUES 拼接
 * 在拦截器里是已知易错点；{@code Db.saveBatch} 是逐条语句 + BATCH 执行器，插件按单行
 * 规则处理，既有性能又不碰插件的边界。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class DataQueryRowRepositoryImpl implements DataQueryRowRepository {

    /** 单批行数：500 行/批在本项目 PG 上稳定，且失败时最多回滚一批 */
    private static final int BATCH_SIZE = 500;

    private final DataQueryRowMapper mapper;

    @Override
    public void batchInsert(List<DataQueryRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<DataQueryRowPO> pos = new ArrayList<>(rows.size());
        for (DataQueryRow row : rows) {
            pos.add(DataQueryRowConverter.toPO(row));
        }
        // saveBatch 在事务内会挂到当前 SqlSession（MybatisPlusConfig 已回填 SqlSessionFactory），
        // 因此和 config 落库、旧行清理处于同一事务；任一批失败整体回滚，不会留下半张表。
        Db.saveBatch(pos, BATCH_SIZE);
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setId(pos.get(i).getId());
        }
        log.info("行数据入库完成：{} 行（批量 {} 行/批）", rows.size(), BATCH_SIZE);
    }

    @Override
    public int deleteByQueryId(Long queryId) {
        LambdaQueryWrapper<DataQueryRowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryRowPO::getQueryId, queryId);
        return mapper.delete(wrapper);
    }

    @Override
    public int countByQueryId(Long queryId) {
        LambdaQueryWrapper<DataQueryRowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryRowPO::getQueryId, queryId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0 : count.intValue();
    }

    @Override
    public List<DataQueryRow> selectByMatchKey(Long queryId, String matchKey, int limit) {
        LambdaQueryWrapper<DataQueryRowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryRowPO::getQueryId, queryId)
                .eq(DataQueryRowPO::getMatchKey, matchKey)
                .orderByAsc(DataQueryRowPO::getRowNo);
        Page<DataQueryRowPO> page = mapper.selectPage(new Page<>(1, limit, false), wrapper);
        return page.getRecords().stream().map(DataQueryRowConverter::toDomain).toList();
    }

    @Override
    public List<DataQueryRow> listByQueryId(Long queryId) {
        LambdaQueryWrapper<DataQueryRowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(DataQueryRowPO::getId, DataQueryRowPO::getQueryId,
                        DataQueryRowPO::getRowNo, DataQueryRowPO::getVals)
                .eq(DataQueryRowPO::getQueryId, queryId)
                .orderByAsc(DataQueryRowPO::getRowNo);
        List<DataQueryRowPO> pos = mapper.selectList(wrapper);
        List<DataQueryRow> rows = new ArrayList<>(pos.size());
        // 只回填 vals/rowNo 供重算 matchKey，不返回 matchKey（调用方要覆盖它）
        for (DataQueryRowPO po : pos) {
            rows.add(DataQueryRowConverter.toDomain(po));
        }
        return rows;
    }
}
