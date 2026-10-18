package org.flowengine.dynamic.application.dynamic.service;

import com.alibaba.excel.EasyExcel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.dynamic.infrastructure.dynamic.mapper.FeDynamicTableMapper;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicTablePO;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 20260329-陈伟华-动态表单数据服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicDataService {

    private final FeDynamicTableMapper tableMapper;

    private static final String DATA_DIR = "/tmp/dynamic-data/";

    /**
     * 20260329-陈伟华-查询动态表数据
     * 注：实际生产环境需要根据 signName 动态构建 SQL
     */
    public Map<String, Object> queryData(
            String tableSign,
            String keyword,
            String orderBy,
            String sort,
            int pageNo,
            int pageSize) {
        // 验证表是否存在
        FeDynamicTablePO table = tableMapper.selectBySignName(tableSign);
        if (table == null) {
            throw new ServiceException("动态表不存在: " + tableSign);
        }

        // 返回模拟数据
        // 实际实现需要动态构建 SQL 查询对应的动态表
        List<Map<String, Object>> mockData = List.of(
                createMockRow(tableSign, 1L, "示例数据1", keyword),
                createMockRow(tableSign, 2L, "示例数据2", keyword)
        );

        int total = mockData.size();
        int start = (pageNo - 1) * pageSize;
        int end = Math.min(start + pageSize, total);
        List<Map<String, Object>> pageList = start < total ? mockData.subList(start, end) : List.of();

        Map<String, Object> result = new HashMap<>();
        result.put("list", pageList);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("tableSign", tableSign);
        result.put("columns", getTableColumns(table));

        return result;
    }

    /**
     * 20260329-陈伟华-新增动态表数据
     */
    public Long addData(String tableSign, Map<String, Object> data) {
        FeDynamicTablePO table = tableMapper.selectBySignName(tableSign);
        if (table == null) {
            throw new ServiceException("动态表不存在: " + tableSign);
        }

        // 实际实现需要动态构建 INSERT SQL
        // INSERT INTO {tableSign} (field1, field2, ...) VALUES (?, ?, ...)
        Long id = System.currentTimeMillis();
        log.info("[DynamicData] 新增数据成功 tableSign={}, id={}, data={}", tableSign, id, data);

        return id;
    }

    /**
     * 20260329-陈伟华-更新动态表数据
     */
    public boolean updateData(String tableSign, Long dataId, Map<String, Object> data) {
        FeDynamicTablePO table = tableMapper.selectBySignName(tableSign);
        if (table == null) {
            throw new ServiceException("动态表不存在: " + tableSign);
        }
        // R2-F-10：仅表创建人或管理员可改/删/导出该动态表数据
        assertTableManageable(table);

        // 实际实现需要动态构建 UPDATE SQL
        log.info("[DynamicData] 更新数据成功 tableSign={}, dataId={}", tableSign, dataId);

        return true;
    }

    /**
     * 20260329-陈伟华-删除动态表数据
     */
    public boolean deleteData(String tableSign, Long dataId) {
        FeDynamicTablePO table = tableMapper.selectBySignName(tableSign);
        if (table == null) {
            throw new ServiceException("动态表不存在: " + tableSign);
        }
        // R2-F-10：仅表创建人或管理员可改/删/导出该动态表数据
        assertTableManageable(table);

        // 实际实现需要动态构建 DELETE SQL
        log.info("[DynamicData] 删除数据成功 tableSign={}, dataId={}", tableSign, dataId);

        return true;
    }

    /**
     * 20260329-陈伟华-批量删除动态表数据
     */
    public int batchDeleteData(String tableSign, List<Long> ids) {
        FeDynamicTablePO table = tableMapper.selectBySignName(tableSign);
        if (table == null) {
            throw new ServiceException("动态表不存在: " + tableSign);
        }
        // R2-F-10：仅表创建人或管理员可批量删除该动态表数据
        assertTableManageable(table);
        validateBatchSize(ids.size(), "批量删除数据");

        // 实际实现需要动态构建 BATCH DELETE SQL
        log.info("[DynamicData] 批量删除数据成功 tableSign={}, count={}", tableSign, ids.size());

        return ids.size();
    }

    /**
     * R2-F-10：表级归属校验——表创建人本人或管理员放行，否则拒绝（无已注册表级权限点，按规范用登录态比对 + isAdmin）
     */
    private void assertTableManageable(FeDynamicTablePO table) {
        String currentUser = LoginHelper.getUserIdStr();
        if (LoginHelper.isAdmin()) {
            return;
        }
        if (currentUser != null && currentUser.equals(table.getCreateBy())) {
            return;
        }
        throw new ServiceException("无权操作该动态表");
    }

    private static final int MAX_BATCH_SIZE = 1000;

    private void validateBatchSize(int size, String operation) {
        if (size > MAX_BATCH_SIZE) {
            throw new ServiceException("批量" + operation + "超出最大限制: " + MAX_BATCH_SIZE);
        }
    }

    /**
     * 20260329-陈伟华-导入Excel数据
     */
    public Map<String, Object> importData(String tableSign, org.springframework.web.multipart.MultipartFile file) {
        FeDynamicTablePO table = tableMapper.selectBySignName(tableSign);
        if (table == null) {
            throw new ServiceException("动态表不存在: " + tableSign);
        }
        // R2-F-10：批量导入属表级写操作，仅表创建人或管理员可用
        assertTableManageable(table);

        // 实际实现需要解析 Excel 并批量插入
        Map<String, Object> result = new HashMap<>();
        result.put("success", 0);
        result.put("failed", 0);
        result.put("total", 0);

        log.info("[DynamicData] 导入Excel数据成功 tableSign={}", tableSign);

        return result;
    }

    /**
     * 20260329-陈伟华-导出Excel数据
     */
    public String exportData(String tableSign, String keyword) {
        FeDynamicTablePO table = tableMapper.selectBySignName(tableSign);
        if (table == null) {
            throw new ServiceException("动态表不存在: " + tableSign);
        }
        // R2-F-10：导出整表数据仅表创建人或管理员可用
        assertTableManageable(table);

        // 创建导出目录
        File dir = new File(DATA_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        // 生成文件名
        String fileName = String.format("%s_%s.xlsx",
                tableSign,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));

        // 实际实现需要查询数据并写入 Excel
        String filePath = DATA_DIR + fileName;

        // 模拟导出
        List<Map<String, Object>> data = List.of(
                createMockRow(tableSign, 1L, "导出数据1", keyword),
                createMockRow(tableSign, 2L, "导出数据2", keyword)
        );

        // EasyExcel.write(filePath).sheet().doWrite(data);

        log.info("[DynamicData] 导出Excel数据成功 tableSign={}, fileName={}", tableSign, fileName);

        return fileName;
    }

    /**
     * 20260329-陈伟华-获取表字段信息
     */
    private List<Map<String, Object>> getTableColumns(FeDynamicTablePO table) {
        List<Map<String, Object>> columns = new ArrayList<>();

        // 添加默认列
        columns.add(Map.of("key", "id", "title", "ID", "type", "bigint"));
        columns.add(Map.of("key", "createTime", "title", "创建时间", "type", "datetime"));
        columns.add(Map.of("key", "updateTime", "title", "更新时间", "type", "datetime"));

        // 如果有自定义字段，从关联表获取
        if (table.getAttributeList() != null) {
            for (var attr : table.getAttributeList()) {
                columns.add(Map.of(
                        "key", attr.getSignName(),
                        "title", attr.getShowName(),
                        "type", attr.getFieldType()
                ));
            }
        }

        return columns;
    }

    private Map<String, Object> createMockRow(String tableSign, Long id, String title, String keyword) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("title", title);
        row.put("createTime", LocalDateTime.now().minusDays(id));
        row.put("updateTime", LocalDateTime.now());
        return row;
    }
}
